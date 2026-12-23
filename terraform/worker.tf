resource "yandex_iam_service_account" "worker" {
  name        = "${var.prefix}-konspect-worker"
  description = "Обработка лекций: файлы, распознавание речи и конспекты"
}

resource "yandex_resourcemanager_folder_iam_member" "worker" {
  for_each  = toset(["ymq.writer", "ai.speechkit-stt.user", "ai.languageModels.user"])
  folder_id = var.folder_id
  role      = each.key
  member    = "serviceAccount:${yandex_iam_service_account.worker.id}"
}

resource "yandex_iam_service_account_static_access_key" "worker" {
  service_account_id = yandex_iam_service_account.worker.id
  description        = "${var.prefix}-worker-storage-queue-key"
}

resource "yandex_lockbox_secret" "worker" {
  name        = "${var.prefix}-worker-credentials"
  description = "Ключи worker: обработка файлов и отправка событий в очередь"
}

resource "yandex_lockbox_secret_version" "worker" {
  secret_id = yandex_lockbox_secret.worker.id

  entries {
    key        = "AWS_ACCESS_KEY_ID"
    text_value = sensitive(yandex_iam_service_account_static_access_key.worker.access_key)
  }

  entries {
    key        = "AWS_SECRET_ACCESS_KEY"
    text_value = yandex_iam_service_account_static_access_key.worker.secret_key
  }
}

resource "yandex_lockbox_secret_iam_member" "worker" {
  secret_id = yandex_lockbox_secret.worker.id
  role      = "lockbox.payloadViewer"
  member    = "serviceAccount:${yandex_iam_service_account.worker.id}"
}
