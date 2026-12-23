output "ydb_connection_string" {
  value = yandex_ydb_database_serverless.app.ydb_full_endpoint
}

output "queue_url" {
  value = yandex_message_queue.jobs.id
}

output "resource_prefix" {
  value = var.prefix
}

output "web_service_account_id" {
  value = yandex_iam_service_account.web.id
}

output "worker_service_account_id" {
  value = yandex_iam_service_account.worker.id
}

output "queue_secret_id" {
  value = yandex_lockbox_secret.web.id
}

output "app_queue_credentials" {
  value = {
    access_key = yandex_iam_service_account_static_access_key.web.access_key
    secret_key = yandex_iam_service_account_static_access_key.web.secret_key
  }
  sensitive = true
}

output "registry_id" {
  value = yandex_container_registry.app.id
}

output "image_url" {
  value = terraform_data.image.output
}

output "web_url" {
  value = yandex_serverless_container.app["web"].url
}

output "storage_bucket" {
  value = yandex_storage_bucket.files.bucket
}
