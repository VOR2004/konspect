#!/usr/bin/env bash
# Сборка и публикация образа во временном билдере с проверяемой очисткой.
set -euo pipefail

buildkit_image='moby/buildkit:buildx-stable-1'
builder_prefix=''
builder_name=''
build_pid=''
runtime_image_owned=false

configure_docker() {
  export PATH="$HOME/yandex-cloud/bin:$PATH"

  if [[ -z "${YC_TOKEN:-}" ]]; then
    printf 'Задайте YC_TOKEN в терминале, из которого запускается terraform apply.\n' >&2
    exit 1
  fi
  if [[ -z "${IMAGE_URL:-}" ]]; then
    printf 'Terraform не передал адрес Docker-образа.\n' >&2
    exit 1
  fi
  if ! command -v docker >/dev/null 2>&1; then
    printf 'Docker не найден в WSL.\n' >&2
    exit 1
  fi
  if ! command -v yc >/dev/null 2>&1; then
    printf 'Yandex Cloud CLI не найден в WSL.\n' >&2
    exit 1
  fi

  export YC_IAM_TOKEN="$YC_TOKEN"
  unset BUILDX_BUILDER
  docker info >/dev/null
  yc container registry configure-docker
}

remove_builder() {
  local name="$1" container volume remaining candidate
  [[ "$name" == "$builder_prefix"* ]] || return 1
  container="buildx_buildkit_${name}0"
  volume="${container}_state"

  # После сбоя регистрация билдера может исчезнуть раньше контейнера или тома.
  docker buildx rm --force "$name" >/dev/null 2>&1 || true
  remaining=$(docker container ls --all --filter "name=^/${container}$" --format '{{.Names}}') || return 1
  if [[ -n "$remaining" ]]; then
    docker container rm --force --volumes "$container" >/dev/null || return 1
  fi
  remaining=$(docker volume ls --filter "name=^${volume}$" --format '{{.Name}}') || return 1
  if [[ -n "$remaining" ]]; then
    docker volume rm "$volume" >/dev/null || return 1
  fi

  # Проверяем реальное отсутствие всех трёх ресурсов, а не только код удаления.
  remaining=$(docker buildx ls --format '{{.Builder.Name}}') || return 1
  while IFS= read -r candidate; do
    [[ "$candidate" != "$name" ]] || return 1
  done <<< "$remaining"
  remaining=$(docker container ls --all --filter "name=^/${container}$" --format '{{.Names}}') || return 1
  [[ -z "$remaining" ]] || return 1
  remaining=$(docker volume ls --filter "name=^${volume}$" --format '{{.Name}}') || return 1
  [[ -z "$remaining" ]]
}

remove_previous_builders() {
  local builders containers volumes old_builder container volume
  builders=$(docker buildx ls --format '{{.Builder.Name}}' | sort -u)
  while IFS= read -r old_builder; do
    if [[ "$old_builder" == "$builder_prefix"* ]]; then
      if ! remove_builder "$old_builder"; then
        printf 'Не удалось очистить прежний builder %s.\n' "$old_builder" >&2
        return 1
      fi
    fi
  done <<< "$builders"

  containers=$(docker container ls --all --format '{{.Names}}')
  while IFS= read -r container; do
    if [[ "$container" == "buildx_buildkit_${builder_prefix}"*0 ]]; then
      old_builder="${container#buildx_buildkit_}"
      remove_builder "${old_builder%0}"
    fi
  done <<< "$containers"

  volumes=$(docker volume ls --filter dangling=true --format '{{.Name}}')
  while IFS= read -r volume; do
    if [[ "$volume" == "buildx_buildkit_${builder_prefix}"*0_state ]]; then
      docker volume rm "$volume" >/dev/null
    fi
  done <<< "$volumes"
}

remove_current_builder() {
  local attempt
  [[ -n "$builder_name" ]] || return 0

  for attempt in 1 2 3; do
    if remove_builder "$builder_name"; then
      printf 'Временный builder %s, его контейнер и том кэша удалены.\n' "$builder_name"
      return 0
    fi
    sleep 1
  done

  printf 'Не удалось полностью удалить временный builder %s.\n' "$builder_name" >&2
  return 1
}

remove_downloaded_buildkit_image() {
  local images
  [[ "$runtime_image_owned" == true ]] || return 0
  images=$(docker image ls --quiet "$buildkit_image") || return 1
  if [[ -n "$images" ]]; then
    docker image rm "$buildkit_image" >/dev/null || return 1
  fi
  images=$(docker image ls --quiet "$buildkit_image") || return 1
  [[ -z "$images" ]]
}

cleanup() {
  local result=$? failed=0
  trap - EXIT
  trap '' INT TERM
  set +e

  if [[ -n "$build_pid" ]]; then
    kill -TERM "$build_pid" 2>/dev/null
  fi
  remove_current_builder || failed=1
  remove_downloaded_buildkit_image || failed=1
  docker info >/dev/null || failed=1

  if (( failed )); then
    printf 'Очистка Docker не завершена. Следующая сборка повторит очистку временных ресурсов проекта.\n' >&2
    if (( result == 0 )); then
      result=1
    fi
  fi
  exit "$result"
}

create_builder() {
  local images
  images=$(docker image ls --quiet "$buildkit_image")
  if [[ -z "$images" ]]; then
    runtime_image_owned=true
  fi
  builder_name="${builder_prefix}$$-${RANDOM}-${RANDOM}"

  docker buildx create --name "$builder_name" --node "${builder_name}0" \
    --driver docker-container --driver-opt "image=$buildkit_image" --bootstrap
}

publish_image() {
  # Публикуем напрямую: локальный containerd не участвует в отправке слоёв.
  docker buildx build \
    --builder "$builder_name" \
    --progress=plain \
    --platform linux/amd64 \
    --provenance=false \
    --sbom=false \
    --output=type=registry,oci-mediatypes=false \
    -t "$IMAGE_URL" . &
  build_pid=$!
  wait "$build_pid"
  build_pid=''
}

main() {
  local project_path project_hash
  configure_docker

  # Очистка ограничена временными ресурсами этой рабочей копии.
  project_path=$(pwd -P)
  project_hash=$(printf '%s' "$project_path" | sha256sum)
  builder_prefix="konspect-tmp-${project_hash:0:12}-"

  trap cleanup EXIT
  trap 'exit 130' INT
  trap 'exit 143' TERM

  remove_previous_builders
  create_builder
  publish_image
}

main
