locals {
  required_apis = toset([
    "artifactregistry.googleapis.com",
    "billingbudgets.googleapis.com",
    "cloudbuild.googleapis.com",
    "compute.googleapis.com",
    "cloudresourcemanager.googleapis.com",
    "firestore.googleapis.com",
    "iam.googleapis.com",
    "run.googleapis.com",
    "secretmanager.googleapis.com",
    "storage.googleapis.com",
  ])
  labels_bucket = trimspace(var.storage_bucket_name) != "" ? var.storage_bucket_name : "${var.name_prefix}-labels-${var.project_id}"
}

data "google_project" "current" {
  project_id = var.project_id

  depends_on = [google_project_service.required]
}

data "google_compute_network" "backend" {
  count   = var.deploy_backend_service ? 1 : 0
  project = var.project_id
  name    = var.vpc_name
}

data "google_compute_subnetwork" "backend" {
  count   = var.deploy_backend_service ? 1 : 0
  project = var.project_id
  name    = var.subnetwork_name
  region  = var.region
}

resource "google_project_service" "required" {
  for_each = local.required_apis

  project            = var.project_id
  service            = each.value
  disable_on_destroy = false
}

resource "google_billing_budget" "monthly" {
  count = trimspace(var.billing_account_id) == "" ? 0 : 1

  billing_account = var.billing_account_id
  display_name    = "${var.name_prefix} monthly cost alert"

  budget_filter {
    projects        = ["projects/${data.google_project.current.number}"]
    calendar_period = "MONTH"
  }

  amount {
    specified_amount {
      currency_code = "USD"
      units         = floor(var.monthly_budget_usd)
      nanos         = floor((var.monthly_budget_usd - floor(var.monthly_budget_usd)) * 1000000000)
    }
  }

  threshold_rules {
    threshold_percent = 0.5
    spend_basis       = "CURRENT_SPEND"
  }

  threshold_rules {
    threshold_percent = 1.0
    spend_basis       = "CURRENT_SPEND"
  }

  threshold_rules {
    threshold_percent = 1.0
    spend_basis       = "FORECASTED_SPEND"
  }

  depends_on = [google_project_service.required]
}

resource "google_artifact_registry_repository" "backend" {
  project       = var.project_id
  location      = var.region
  repository_id = "${var.name_prefix}-backend"
  description   = "Container images for the ShelfSense API"
  format        = "DOCKER"

  depends_on = [google_project_service.required]
}

resource "google_service_account" "backend" {
  project      = var.project_id
  account_id   = "${var.name_prefix}-api"
  display_name = "ShelfSense API runtime"

  depends_on = [google_project_service.required]
}

resource "google_project_iam_member" "firestore_user" {
  project = var.project_id
  role    = "roles/datastore.user"
  member  = "serviceAccount:${google_service_account.backend.email}"
}

resource "google_storage_bucket" "labels" {
  project                     = var.project_id
  name                        = local.labels_bucket
  location                    = var.region
  uniform_bucket_level_access = true
  public_access_prevention    = "enforced"
  force_destroy               = false

  labels = {
    app = var.name_prefix
  }

  depends_on = [google_project_service.required]
}

resource "google_storage_bucket_iam_member" "labels_access" {
  bucket = google_storage_bucket.labels.name
  role   = "roles/storage.objectAdmin"
  member = "serviceAccount:${google_service_account.backend.email}"
}

resource "google_secret_manager_secret_iam_member" "runtime_access" {
  for_each = var.runtime_secret_ids

  project   = var.project_id
  secret_id = each.value
  role      = "roles/secretmanager.secretAccessor"
  member    = "serviceAccount:${google_service_account.backend.email}"
}

resource "google_cloud_run_v2_service" "backend" {
  count = var.deploy_backend_service ? 1 : 0

  project             = var.project_id
  name                = "${var.name_prefix}-api"
  location            = var.region
  ingress             = "INGRESS_TRAFFIC_ALL"
  deletion_protection = var.deletion_protection

  template {
    service_account                  = google_service_account.backend.email
    timeout                          = "30s"
    max_instance_request_concurrency = 40

    scaling {
      min_instance_count = 0
      max_instance_count = var.max_backend_instances
    }

    vpc_access {
      egress = "PRIVATE_RANGES_ONLY"

      network_interfaces {
        network    = data.google_compute_network.backend[0].id
        subnetwork = data.google_compute_subnetwork.backend[0].id
      }
    }

    containers {
      image = var.backend_image

      ports {
        container_port = 8080
      }

      resources {
        limits = {
          cpu    = "1"
          memory = "512Mi"
        }
      }

      env {
        name  = "GOOGLE_CLOUD_PROJECT"
        value = var.project_id
      }

      env {
        name  = "GOOGLE_CLIENT_IDS"
        value = join(",", var.google_client_ids)
      }

      env {
        name  = "SHELF_SENSE_LOCAL_AUTH"
        value = "false"
      }

      env {
        name  = "SHELF_SENSE_DATA_BACKEND"
        value = "firestore"
      }

      env {
        name  = "SHELF_SENSE_TIMEZONE"
        value = var.timezone
      }

      env {
        name  = "STORAGE_BACKEND"
        value = "gcs"
      }

      env {
        name  = "STORAGE_BUCKET"
        value = google_storage_bucket.labels.name
      }

      env {
        name  = "CORS_ALLOWED_ORIGINS"
        value = join(",", var.cors_allowed_origins)
      }

      startup_probe {
        initial_delay_seconds = 0
        timeout_seconds       = 2
        period_seconds        = 5
        failure_threshold     = 12

        http_get {
          path = "/health"
          port = 8080
        }
      }

      liveness_probe {
        initial_delay_seconds = 0
        timeout_seconds       = 2
        period_seconds        = 10
        failure_threshold     = 3

        http_get {
          path = "/health"
          port = 8080
        }
      }
    }

    labels = {
      app = var.name_prefix
    }
  }

  depends_on = [
    google_project_service.required,
    google_project_iam_member.firestore_user,
    google_storage_bucket_iam_member.labels_access,
  ]

  lifecycle {
    precondition {
      condition     = trimspace(var.backend_image) != ""
      error_message = "Set backend_image to an Artifact Registry image before deploying the backend service."
    }

    precondition {
      condition     = length(var.google_client_ids) > 0
      error_message = "Set google_client_ids to the OAuth client IDs used by the app before deploying the API."
    }

    precondition {
      condition     = trimspace(var.vpc_name) != "" && trimspace(var.subnetwork_name) != ""
      error_message = "Set vpc_name and subnetwork_name to existing resources before deploying Cloud Run."
    }
  }
}

resource "google_cloud_run_v2_service_iam_member" "public_invoker" {
  count = var.deploy_backend_service && var.allow_public_invoker ? 1 : 0

  project  = var.project_id
  location = google_cloud_run_v2_service.backend[0].location
  name     = google_cloud_run_v2_service.backend[0].name
  role     = "roles/run.invoker"
  member   = "allUsers"
}
