# Паузы дают сервисам время применить изменения; доступность API они не проверяют.
resource "time_sleep" "iam_ready" {
  create_duration = "20s"
  triggers = {
    configuration = sha256(jsonencode({
      queue_manager_role    = yandex_resourcemanager_folder_iam_member.queue_manager.id
      queue_manager_key     = yandex_iam_service_account_static_access_key.queue_manager.id
      queue_reader          = yandex_resourcemanager_folder_iam_member.queue_reader.id
      web_roles             = { for role, binding in yandex_resourcemanager_folder_iam_member.web : role => binding.id }
      worker_roles          = { for role, binding in yandex_resourcemanager_folder_iam_member.worker : role => binding.id }
      database_access       = yandex_ydb_database_iam_binding.application.members
      registry_access       = yandex_container_registry_iam_binding.image_pull.members
      web_storage           = yandex_storage_bucket_iam_binding.web.members
      worker_storage        = yandex_storage_bucket_iam_binding.worker.members
      web_secret            = yandex_lockbox_secret_iam_member.web.id
      worker_secret         = yandex_lockbox_secret_iam_member.worker.id
      web_secret_version    = yandex_lockbox_secret_version.web.id
      worker_secret_version = yandex_lockbox_secret_version.worker.id
    }))
  }
}

resource "time_sleep" "invoker_ready" {
  create_duration = "10s"
  triggers = {
    public_web = yandex_serverless_container_iam_binding.public_web.id
    worker     = yandex_serverless_container_iam_binding.maintenance.id
  }
}
