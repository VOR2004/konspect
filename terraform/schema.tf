# При переходе со старой конфигурации сохраняем таблицы и их данные.
removed {
  from = yandex_ydb_table.app
  lifecycle {
    destroy = false
  }
}

resource "terraform_data" "schema" {
  triggers_replace = {
    runner_hash       = filesha256("${path.module}/schema.tf")
    connection_string = yandex_ydb_database_serverless.app.ydb_full_endpoint
    image_url         = terraform_data.image.output
    schema = jsonencode({
      prefix           = var.prefix
      tables           = local.table_columns
      nullable_columns = local.nullable_columns
    })
  }

  provisioner "local-exec" {
    command = <<-EOT
      set -eu
      cleanup_image() {
        initializer_status=$?
        trap - EXIT
        if ! docker image rm "$IMAGE_URL" >/dev/null; then
          printf 'Не удалось удалить локальный тег образа %s.\n' "$IMAGE_URL" >&2
        fi
        exit "$initializer_status"
      }
      trap cleanup_image EXIT
      export YC_IAM_TOKEN="$YC_TOKEN"
      docker run --rm --entrypoint java \
        -e YC_TOKEN -e YDB_CONNECTION_STRING -e YDB_SCHEMA \
        "$IMAGE_URL" -cp '/opt/konspect/lib/*' \
        ru.itis.infrastructure.ydb.YdbSchemaInitializer
    EOT
    environment = {
      IMAGE_URL             = self.triggers_replace.image_url
      YDB_CONNECTION_STRING = self.triggers_replace.connection_string
      YDB_SCHEMA            = self.triggers_replace.schema
    }
  }
}
