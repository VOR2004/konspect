terraform {
  required_version = ">= 1.9.0"

  required_providers {
    time = {
      source  = "hashicorp/time"
      version = "~> 0.13.0"
    }
    yandex = {
      source  = "yandex-cloud/yandex"
      version = ">= 0.150.0, < 1.0.0"
    }
  }
}

provider "yandex" {
  cloud_id  = var.cloud_id
  folder_id = var.folder_id
}
