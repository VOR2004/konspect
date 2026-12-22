variable "cloud_id" {
  type        = string
  description = "ID облака Yandex Cloud"
}

variable "folder_id" {
  type        = string
  description = "ID каталога Yandex Cloud"
}

variable "prefix" {
  type        = string
  description = "Общий префикс имён ресурсов"
  default     = "vvot11"

  validation {
    condition     = can(regex("^[a-z][a-z0-9-]{1,39}$", var.prefix))
    error_message = "Префикс должен начинаться с буквы и содержать 2–40 строчных букв, цифр или дефисов."
  }
}
