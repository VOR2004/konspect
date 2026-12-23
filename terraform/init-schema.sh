#!/usr/bin/env bash
# Запуск Java-инициализатора YDB и удаление его локальных ресурсов Docker.
set -euo pipefail

initializer_label=''

remove_initializer_container() {
  local containers
  containers=$(docker container ls --all --filter "name=^/$INIT_CONTAINER$" --format '{{.ID}}') || return 1
  if [[ -n "$containers" ]]; then
    docker container rm --force --volumes "$INIT_CONTAINER" >/dev/null || return 1
  fi
  containers=$(docker container ls --all --filter "name=^/$INIT_CONTAINER$" --format '{{.ID}}') || return 1
  [[ -z "$containers" ]]
}

remove_initializer_image() {
  local images
  images=$(docker image ls --quiet "$IMAGE_URL") || return 1
  if [[ -n "$images" ]]; then
    docker image rm "$IMAGE_URL" >/dev/null || return 1
  fi
  images=$(docker image ls --quiet "$IMAGE_URL") || return 1
  [[ -z "$images" ]]
}

cleanup() {
  local result=$? failed=0
  trap - EXIT
  trap '' INT TERM
  set +e

  remove_initializer_container || failed=1
  remove_initializer_image || failed=1
  if (( failed )); then
    printf 'Не удалось полностью очистить локальный контейнер или тег образа инициализатора.\n' >&2
    if (( result == 0 )); then
      result=1
    fi
  fi
  exit "$result"
}

remove_previous_initializers() {
  local containers container
  containers=$(docker container ls --all --filter "label=$initializer_label" --format '{{.ID}}')
  for container in $containers; do
    docker container rm --force --volumes "$container" >/dev/null
  done
}

initialize_schema() {
  docker run --rm --name "$INIT_CONTAINER" --label "$initializer_label" --entrypoint java \
    -e YC_TOKEN -e YDB_CONNECTION_STRING -e YDB_SCHEMA \
    "$IMAGE_URL" -cp '/opt/konspect/lib/*' \
    ru.itis.infrastructure.ydb.YdbSchemaInitializer
}

main() {
  local project_hash
  export PATH="$HOME/yandex-cloud/bin:$PATH"
  export YC_IAM_TOKEN="$YC_TOKEN"
  project_hash=$(printf '%s' "$PWD" | sha256sum)
  initializer_label="ru.itis.konspect.initializer=${project_hash%% *}"

  trap cleanup EXIT
  trap 'exit 130' INT
  trap 'exit 143' TERM

  remove_previous_initializers
  initialize_schema
}

main
