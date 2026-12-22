resource "yandex_ydb_database_serverless" "app" {
  name                = "${var.prefix}-konspect-db"
  deletion_protection = false

  serverless_database {
    enable_throttling_rcu_limit = true
    provisioned_rcu_limit       = 0
    throttling_rcu_limit        = 10
    storage_size_limit          = 1
  }
}

locals {
  nullable_columns = toset([
    "stage", "revision", "available_at", "state_json", "event_id", "next_at", "pdf_key", "finished_at",
  ])

  table_columns = {
    jobs = {
      id         = "Utf8"
      created_at = "Int64"
      title      = "Utf8"
      video_url  = "Utf8"
      status     = "Utf8"
    }
    outbox = {
      id           = "Utf8"
      job_id       = "Utf8"
      created_at   = "Int64"
      stage        = "Utf8"
      revision     = "Int64"
      available_at = "Int64"
    }
    processing = {
      id          = "Utf8"
      lease_token = "Utf8"
      lease_until = "Int64"
      attempts    = "Int64"
      video_key   = "Utf8"
      error       = "Utf8"
      stage       = "Utf8"
      revision    = "Int64"
      state_json  = "Utf8"
      event_id    = "Utf8"
      next_at     = "Int64"
      pdf_key     = "Utf8"
      finished_at = "Int64"
    }
  }
}

resource "yandex_ydb_table" "app" {
  for_each          = local.table_columns
  path              = "${var.prefix}-${each.key}"
  connection_string = yandex_ydb_database_serverless.app.ydb_full_endpoint
  primary_key       = ["id"]

  dynamic "column" {
    for_each = each.value
    content {
      name     = column.key
      type     = column.value
      not_null = !contains(local.nullable_columns, column.key)
    }
  }
}

resource "yandex_iam_service_account" "queue_manager" {
  name        = "${var.prefix}-queue-manager"
  description = "Terraform: создание и удаление очереди приложения"
}

resource "yandex_resourcemanager_folder_iam_member" "queue_manager" {
  folder_id = var.folder_id
  role      = "ymq.admin"
  member    = "serviceAccount:${yandex_iam_service_account.queue_manager.id}"
}

resource "yandex_iam_service_account_static_access_key" "queue_manager" {
  service_account_id = yandex_iam_service_account.queue_manager.id
  description        = "${var.prefix}-queue-management-key"
}

resource "yandex_message_queue" "jobs" {
  name                       = "${var.prefix}-konspect-jobs"
  visibility_timeout_seconds = 660
  receive_wait_time_seconds  = 20
  message_retention_seconds  = 86400
  access_key                 = sensitive(yandex_iam_service_account_static_access_key.queue_manager.access_key)
  secret_key                 = yandex_iam_service_account_static_access_key.queue_manager.secret_key
  depends_on                 = [yandex_resourcemanager_folder_iam_member.queue_manager]
}

resource "yandex_iam_service_account" "web" {
  name        = "${var.prefix}-konspect-web"
  description = "Веб-приложение: создание задач и отправка событий"
}

resource "yandex_resourcemanager_folder_iam_member" "web" {
  for_each  = toset(["ymq.writer", "ydb.editor", "ai.speechkit-stt.user", "ai.languageModels.user"])
  folder_id = var.folder_id
  role      = each.key
  member    = "serviceAccount:${yandex_iam_service_account.web.id}"
}

resource "yandex_iam_service_account_static_access_key" "web" {
  service_account_id = yandex_iam_service_account.web.id
  description        = "${var.prefix}-web-queue-key"
}

resource "yandex_lockbox_secret" "web" {
  name        = "${var.prefix}-web-credentials"
  description = "Учётные данные веб-приложения для очереди"
}

resource "yandex_lockbox_secret_version" "web" {
  secret_id = yandex_lockbox_secret.web.id

  entries {
    key        = "AWS_ACCESS_KEY_ID"
    text_value = sensitive(yandex_iam_service_account_static_access_key.web.access_key)
  }

  entries {
    key        = "AWS_SECRET_ACCESS_KEY"
    text_value = yandex_iam_service_account_static_access_key.web.secret_key
  }
}

resource "yandex_lockbox_secret_iam_member" "web" {
  secret_id = yandex_lockbox_secret.web.id
  role      = "lockbox.payloadViewer"
  member    = "serviceAccount:${yandex_iam_service_account.web.id}"
}
