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
    script_hash       = filesha256("${path.module}/init-schema.sh")
    connection_string = yandex_ydb_database_serverless.app.ydb_full_endpoint
    image_url         = terraform_data.image.output
    schema = jsonencode({
      prefix           = var.prefix
      tables           = local.table_columns
      nullable_columns = local.nullable_columns
    })
  }

  provisioner "local-exec" {
    command     = "bash \"$INIT_SCRIPT\""
    working_dir = abspath(path.module)
    environment = {
      INIT_SCRIPT           = abspath("${path.module}/init-schema.sh")
      INIT_CONTAINER        = "konspect-init-${self.id}"
      IMAGE_URL             = self.triggers_replace.image_url
      YDB_CONNECTION_STRING = self.triggers_replace.connection_string
      YDB_SCHEMA            = self.triggers_replace.schema
    }
  }
}
