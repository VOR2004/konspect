#!/usr/bin/env python3
"""Удаляет образы только заданного реестра перед его удалением Terraform."""

import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys


def empty_registry(registry_id, yc, environment):
    if not re.fullmatch(r"crp[a-z0-9]+", registry_id):
        raise ValueError("Не передан корректный ID реестра из Terraform")

    while True:
        result = subprocess.run(
            [yc, "container", "image", "list", "--registry-id", registry_id,
             "--limit", "1000", "--format", "json"],
            env=environment, check=True, stdout=subprocess.PIPE, text=True,
        )
        images = json.loads(result.stdout)
        if not isinstance(images, list):
            raise ValueError("CLI вернул некорректный список образов")
        image_ids = []
        for image in images:
            image_id = image.get("id") if isinstance(image, dict) else None
            if not isinstance(image_id, str) or not re.fullmatch(r"crp[a-z0-9]+", image_id):
                raise ValueError("CLI вернул некорректный ID образа")
            image_ids.append(image_id)
        if not image_ids:
            return

        # После удаления заново читаем первую страницу: удаление сдвигает страницы.
        for image_id in dict.fromkeys(image_ids):
            print("Удаление Docker-образа " + image_id, flush=True)
            subprocess.run([yc, "container", "image", "delete", "--id", image_id],
                           env=environment, check=True)


def main():
    token = os.environ.get("YC_TOKEN", "")
    if not token.strip():
        raise ValueError("Задайте YC_TOKEN перед terraform destroy")
    yc = shutil.which("yc") or str(Path.home() / "yandex-cloud/bin/yc")
    environment = os.environ.copy()
    environment["YC_IAM_TOKEN"] = token
    empty_registry(os.environ.get("REGISTRY_ID", ""), yc, environment)


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        sys.exit("Не удалось очистить реестр: " + str(error))
