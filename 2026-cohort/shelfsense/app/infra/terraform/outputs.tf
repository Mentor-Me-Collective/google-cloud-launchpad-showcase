output "artifact_registry_repository" {
  description = "Repository path for ShelfSense API container images."
  value       = "${var.region}-docker.pkg.dev/${var.project_id}/${google_artifact_registry_repository.backend.repository_id}"
}

output "backend_service_account_email" {
  description = "Runtime service account for the API."
  value       = google_service_account.backend.email
}

output "label_storage_bucket" {
  description = "Private Cloud Storage bucket used for uploaded label images."
  value       = google_storage_bucket.labels.name
}

output "backend_service_url" {
  description = "Cloud Run URL; null until deploy_backend_service is enabled."
  value       = try(google_cloud_run_v2_service.backend[0].uri, null)
}
