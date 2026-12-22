locals {
  image_sources = {
    dockerfile   = filesha256("${path.module}/../Dockerfile")
    dockerignore = filesha256("${path.module}/../.dockerignore")
    build_gradle = filesha256("${path.module}/../build.gradle.kts")
    settings     = filesha256("${path.module}/../settings.gradle.kts")
    build_step   = filesha256("${path.module}/build-image.sh")
    application = {
      for file in fileset("${path.module}/../src/main", "**") :
      file => filesha256("${path.module}/../src/main/${file}")
    }
  }

  image_tag = sha256(jsonencode(local.image_sources))
  image_url = "cr.yandex/${yandex_container_registry.app.id}/${var.prefix}-konspect:${local.image_tag}"
}

resource "terraform_data" "image" {
  input = local.image_url

  triggers_replace = {
    source_hash = local.image_tag
    image_url   = local.image_url
  }

  provisioner "local-exec" {
    command     = "bash \"$BUILD_SCRIPT\""
    working_dir = abspath("${path.module}/..")
    environment = {
      BUILD_SCRIPT = abspath("${path.module}/build-image.sh")
      IMAGE_URL    = self.input
    }
  }

  depends_on = [yandex_container_registry_iam_binding.image_pull]
}
