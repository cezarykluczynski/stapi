variable "name" {
  description = "Prefix of all resource names."
  type        = string
  default     = "stapi"
}

variable "region" {
  type    = string
  default = "eu-central-1"
}

variable "etl_image" {
  description = "Public image; its PostgreSQL version should match the one in the Dockerfile of the API."
  type        = string
  default     = "postgres:17.12-trixie"
}

variable "etl_git_ref" {
  description = "Branch or tag that is cloned and built at the start of each task."
  type        = string
  default     = "master"
}

variable "etl_cpu" {
  description = "1024 is one vCPU."
  type        = number
  default     = 2048
}

variable "etl_memory" {
  description = "In MB, shared by Java and PostgreSQL."
  type        = number
  default     = 8192
}

variable "etl_disk" {
  description = "In GiB, from 21 to 200; the first 20 are free."
  type        = number
  default     = 40
}

variable "docker_hub_user" {
  type    = string
  default = "cezarykluczynski"
}
