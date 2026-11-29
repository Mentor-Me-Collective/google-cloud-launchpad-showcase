# ShelfSense Cloud Run backend

This Terraform configuration prepares the backend only. The Expo frontend
continues to run separately.

It manages:

- Artifact Registry for the API image.
- A dedicated Cloud Run runtime service account with Firestore access.
- A private Cloud Storage bucket for label photos.
- An optional public Cloud Run API, protected by the app's Google sign-in and
  shop allow-list.
- Cloud Run private-range egress through the VPC and subnet you already created.
- Optional Secret Manager access grants and a monthly billing alert.

It does not create, replace, or manage your VPC, subnet, or Firestore database.
Set the existing VPC/subnet names in `terraform.tfvars`. The Firestore API must
be enabled and a default Firestore database must already exist in the project.
The backend uses Cloud Run Application Default Credentials through its runtime
service account; do not create or upload a service-account key.

## Application behavior and security

- Production persistence is Firestore (`SHELF_SENSE_DATA_BACKEND=firestore`).
  Cloud Run's filesystem is not used as a database.
- Firestore REST requests use ADC and the runtime account receives
  `roles/datastore.user`.
- Label images use the private Cloud Storage bucket; the runtime account gets
  object access on that bucket only.
- Local email sign-in is disabled in production.
- The service has a public HTTPS URL so the phone/browser frontend can reach it.
  Data APIs still require the existing Google sign-in and shop allow-list. CORS
  is not an authentication boundary.
- Offline changes remain on-device and synchronize when the client is online
  and signed in again.
- Pub/Sub and scheduled analytics remain local/deferred integrations.

## Prerequisites

1. A billed Google Cloud project with Firestore enabled and its default database
   created.
2. The existing VPC and regional subnet name. The subnet must be usable for
   Cloud Run Direct VPC egress.
3. Terraform 1.6+ and Google Cloud credentials via Application Default
   Credentials. Do not commit `terraform.tfvars` or credentials.
4. The Google OAuth Web, iOS, and Android client IDs used by the app.

## Configure and deploy

From this directory, copy and edit the example:

```powershell
Copy-Item terraform.tfvars.example terraform.tfvars
# Set project_id, region, vpc_name, subnetwork_name, and review the other values.
terraform init
terraform fmt -check -recursive
terraform validate
terraform plan
```

Review the plan; it enables APIs and creates Artifact Registry, the runtime
service account and IAM grants, and a private label-image bucket. It does not
deploy Cloud Run in the first pass:

```hcl
deploy_backend_service = false
```

After applying that reviewed plan, build and push the backend image from the
repository root:

```powershell
gcloud builds submit --project PROJECT_ID --region REGION `
  --tag REGION-docker.pkg.dev/PROJECT_ID/shelfsense-backend/api:VERSION .\backend
```

Then set `deploy_backend_service = true`, set `backend_image` to that immutable
image URI, and set `google_client_ids` to every client ID configured in Expo.
Review the second plan carefully
before applying. Public invocation is enabled by default because the Expo app
runs on user devices; application authentication remains required for data APIs.

After deployment, set the Expo app's `EXPO_PUBLIC_API_MODE=live`,
`EXPO_PUBLIC_API_BASE_URL` to the Cloud Run URL, and configure its Google OAuth
client IDs to match `google_client_ids`.

## Migrate and allow-list a shop

Before switching clients to Cloud Run, migrate the existing local SQLite shop
data or create an allow-list entry directly in Firestore. From `backend/`, use
ADC for your operator account and set the production project:

```powershell
gcloud auth application-default login
$env:GOOGLE_CLOUD_PROJECT = "PROJECT_ID"
$env:SHELF_SENSE_DATA_BACKEND = "firestore"
$env:FIRESTORE_EMULATOR_HOST = ""
$env:SHELF_SENSE_DB_PATH = "data\shelfsense.sqlite3"
.\.venv\Scripts\python.exe -m app.cli migrate-firestore --shop-id SHOP_ID
.\.venv\Scripts\python.exe -m app.cli verify-firestore --shop-id SHOP_ID
```

To create an allow-list entry without migrating a local database:

```powershell
.\.venv\Scripts\python.exe -m app.cli allowlist add `
  --email owner@example.com --shop-id SHOP_ID --shop-name "My Shop"
```

Do not enable local email authentication in Cloud Run. Keep secrets and
`terraform.tfvars` out of source control. Terraform apply/deploy is intentionally
not run as part of this repository change.
