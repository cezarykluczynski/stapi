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

variable "etl_step_check" {
  description = "Whether Claude checks the data after each step. Every checked step costs money."
  type        = bool
  default     = true
}

variable "etl_step_fix" {
  description = "Whether Claude writes a correction after a check or a failed step stopped the run. Needs etl_step_check. Every correction costs money."
  type        = bool
  default     = true
}

variable "etl_previous_run_id" {
  description = "Run that made the data served by stapi.co. Needed only when its name is not the data version, like 2027-01."
  type        = string
  default     = ""
}

variable "etl_schedule" {
  description = "Whether a run starts by itself every month."
  type        = bool
  default     = true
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
