resource "yandex_storage_bucket" "files" {
  bucket        = "${var.prefix}-files-${substr(var.folder_id, 0, 12)}"
  folder_id     = var.folder_id
  force_destroy = true

  anonymous_access_flags {
    read        = false
    list        = false
    config_read = false
  }

  lifecycle_rule {
    id                                     = "${var.prefix}-abort-incomplete"
    enabled                                = true
    abort_incomplete_multipart_upload_days = 1

    filter {
      prefix = "tmp/"
    }
  }
}

resource "yandex_storage_bucket_iam_binding" "worker" {
  bucket  = yandex_storage_bucket.files.bucket
  role    = "storage.editor"
  members = ["serviceAccount:${yandex_iam_service_account.worker.id}"]
}

resource "yandex_storage_bucket_iam_binding" "web" {
  bucket  = yandex_storage_bucket.files.bucket
  role    = "storage.viewer"
  members = ["serviceAccount:${yandex_iam_service_account.web.id}"]
}
