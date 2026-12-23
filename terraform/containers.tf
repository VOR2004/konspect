resource "yandex_container_registry" "app" {
  name = "${var.prefix}-konspect-registry"

  provisioner "local-exec" {
    when    = destroy
    command = "python3 ./empty-registry.py"
    environment = {
      REGISTRY_ID = self.id
    }
  }
}

resource "yandex_container_registry_iam_binding" "image_pull" {
  registry_id = yandex_container_registry.app.id
  role        = "container-registry.images.puller"
  members = [
    "serviceAccount:${yandex_iam_service_account.web.id}",
    "serviceAccount:${yandex_iam_service_account.worker.id}",
  ]
}

resource "yandex_iam_service_account" "maintenance_trigger" {
  name        = "${var.prefix}-maintenance-trigger"
  description = "Чтение очереди и вызов закрытого worker по очереди и таймеру"
}

locals {
  container_modes = {
    web = {
      memory         = 512
      timeout        = "30s"
      account_id     = yandex_iam_service_account.web.id
      secret_id      = yandex_lockbox_secret.web.id
      secret_version = yandex_lockbox_secret_version.web.id
    }
    worker = {
      memory         = 1024
      timeout        = "600s"
      account_id     = yandex_iam_service_account.worker.id
      secret_id      = yandex_lockbox_secret.worker.id
      secret_version = yandex_lockbox_secret_version.worker.id
    }
  }
}

resource "yandex_serverless_container" "app" {
  for_each           = local.container_modes
  name               = "${var.prefix}-konspect-${each.key}"
  memory             = each.value.memory
  cores              = 1
  core_fraction      = 100
  concurrency        = each.key == "worker" ? 2 : 1
  execution_timeout  = each.value.timeout
  service_account_id = each.value.account_id

  runtime {
    type = "http"
  }

  image {
    url = terraform_data.image.output
    environment = {
      FOLDER_ID             = var.folder_id
      SUMMARY_MODEL_URI     = "gpt://${var.folder_id}/yandexgpt-5.1"
      APP_MODE              = each.key
      APP_TIMEZONE          = "Europe/Moscow"
      YDB_AUTH_MODE         = "metadata"
      YDB_CONNECTION_STRING = yandex_ydb_database_serverless.app.ydb_full_endpoint
      QUEUE_URL             = yandex_message_queue.jobs.id
      RESOURCE_PREFIX       = var.prefix
      STORAGE_BUCKET        = yandex_storage_bucket.files.bucket
    }
  }

  dynamic "secrets" {
    for_each = toset(["AWS_ACCESS_KEY_ID", "AWS_SECRET_ACCESS_KEY"])
    content {
      id                   = each.value.secret_id
      version_id           = each.value.secret_version
      key                  = secrets.value
      environment_variable = secrets.value
    }
  }

  metadata_options {
    gce_http_endpoint = 1
  }

  log_options {
    disabled = true
  }

  depends_on = [
    time_sleep.iam_ready,
    terraform_data.schema,
  ]
}

resource "yandex_resourcemanager_folder_iam_member" "queue_reader" {
  folder_id = var.folder_id
  role      = "ymq.reader"
  member    = "serviceAccount:${yandex_iam_service_account.maintenance_trigger.id}"
}

resource "yandex_function_trigger" "jobs" {
  name = "${var.prefix}-jobs-trigger"

  message_queue {
    queue_id           = yandex_message_queue.jobs.arn
    service_account_id = yandex_iam_service_account.maintenance_trigger.id
    batch_size         = "1"
    batch_cutoff       = "1"
    visibility_timeout = "660"
  }

  container {
    id                 = yandex_serverless_container.app["worker"].id
    path               = "/queue"
    service_account_id = yandex_iam_service_account.maintenance_trigger.id
  }

  depends_on = [
    time_sleep.invoker_ready,
  ]
}

resource "yandex_serverless_container_iam_binding" "public_web" {
  container_id = yandex_serverless_container.app["web"].id
  role         = "serverless-containers.containerInvoker"
  members      = ["system:allUsers"]
}

resource "yandex_serverless_container_iam_binding" "maintenance" {
  container_id = yandex_serverless_container.app["worker"].id
  role         = "serverless-containers.containerInvoker"
  members      = ["serviceAccount:${yandex_iam_service_account.maintenance_trigger.id}"]
}

resource "yandex_function_trigger" "maintenance" {
  name = "${var.prefix}-maintenance-timer"

  timer {
    cron_expression = "* * * * ? *"
  }

  container {
    id                 = yandex_serverless_container.app["worker"].id
    path               = "/"
    service_account_id = yandex_iam_service_account.maintenance_trigger.id
    retry_attempts     = "3"
    retry_interval     = "10"
  }

  depends_on = [time_sleep.invoker_ready]
}
