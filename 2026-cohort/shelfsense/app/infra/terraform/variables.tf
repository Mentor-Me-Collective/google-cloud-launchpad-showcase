variable "project_id" {
  description = "Google Cloud project ID. The project must already exist and have billing enabled."
  type        = string

  validation {
    condition     = can(regex("^[a-z][a-z0-9-]{4,28}[a-z0-9]$", var.project_id))
    error_message = "project_id must be a valid Google Cloud project ID."
  }
}

variable "billing_account_id" {
  description = "Optional billing account ID. Set to create the PRD's monthly budget alert."
  type        = string
  default     = ""
}

variable "monthly_budget_usd" {
  description = "Monthly budget alert threshold in USD when billing_account_id is set."
  type        = number
  default     = 5

  validation {
    condition     = var.monthly_budget_usd >= 1
    error_message = "monthly_budget_usd must be at least 1 USD."
  }
}

variable "region" {
  description = "Region for Cloud Run, Artifact Registry, and label-image storage."
  type        = string
  default     = "africa-south1"
}

variable "name_prefix" {
  description = "Prefix used for names of ShelfSense resources."
  type        = string
  default     = "shelfsense"

  validation {
    condition     = can(regex("^[a-z][a-z0-9-]{1,20}[a-z0-9]$", var.name_prefix))
    error_message = "name_prefix must be 3-22 lowercase letters, digits, or hyphens, and start with a letter."
  }
}

variable "vpc_name" {
  description = "Name of the existing VPC used for Cloud Run private-range egress."
  type        = string
  default     = ""
}

variable "subnetwork_name" {
  description = "Name of the existing regional subnet used for Cloud Run private-range egress."
  type        = string
  default     = ""
}

variable "storage_bucket_name" {
  description = "Optional globally unique name for the private Cloud Storage label-image bucket."
  type        = string
  default     = ""
}

variable "backend_image" {
  description = "Immutable Artifact Registry image URI to deploy when deploy_backend_service is true."
  type        = string
  default     = ""
}

variable "google_client_ids" {
  description = "Google OAuth client IDs accepted as sign-in token audiences (not secrets)."
  type        = set(string)
  default     = []
}

variable "cors_allowed_origins" {
  description = "Browser origins allowed by CORS. This is not an API access-control mechanism."
  type        = set(string)
  default     = ["*"]
}

variable "deploy_backend_service" {
  description = "Create the Cloud Run API after its image, OAuth client ID, and existing VPC/subnet are configured."
  type        = bool
  default     = false
}

variable "allow_public_invoker" {
  description = "Allow public HTTPS invocation; backend Google sign-in and shop allow-list checks remain required for data APIs."
  type        = bool
  default     = true
}

variable "max_backend_instances" {
  description = "Maximum Cloud Run instances, capped at two to match the pilot cost limit."
  type        = number
  default     = 2

  validation {
    condition     = var.max_backend_instances >= 1 && var.max_backend_instances <= 2
    error_message = "max_backend_instances must be 1 or 2."
  }
}

variable "runtime_secret_ids" {
  description = "Existing Secret Manager secret IDs the runtime may access. Grant is scoped to each listed secret."
  type        = set(string)
  default     = []
}

variable "timezone" {
  description = "IANA timezone used by the backend."
  type        = string
  default     = "Africa/Johannesburg"
}

variable "deletion_protection" {
  description = "Protect the Cloud Run API from accidental Terraform deletion."
  type        = bool
  default     = true
}
