#!/usr/bin/env bash
set -euo pipefail

export PATH="$HOME/yandex-cloud/bin:$PATH"

if [[ -z "${YC_TOKEN:-}" ]]; then
  printf 'Задайте YC_TOKEN в терминале, из которого запускается terraform apply.\n' >&2
  exit 1
fi

# yc и Docker credential helper используют тот же IAM-токен, что и Terraform.
export YC_IAM_TOKEN="$YC_TOKEN"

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

docker info >/dev/null
yc container registry configure-docker

registry_id="${IMAGE_URL#cr.yandex/}"
registry_id="${registry_id%%/*}"
builder_name="konspect-${registry_id}"

if ! docker buildx inspect "$builder_name" >/dev/null 2>&1; then
  docker buildx create --name "$builder_name" --driver docker-container
fi

docker buildx build \
  --builder "$builder_name" \
  --progress=plain \
  --platform linux/amd64 \
  --provenance=false \
  --sbom=false \
  --output=type=registry,oci-mediatypes=false \
  --load \
  -t "$IMAGE_URL" .
