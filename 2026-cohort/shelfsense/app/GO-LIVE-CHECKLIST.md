# ShelfSense go-live checklist

This checklist is based on the current repository. It distinguishes running the
authenticated app locally from launching it for real users. The repository has
a local FastAPI + SQLite backend and Expo client, plus a Firestore-backed Cloud
Run deployment configuration. Production infrastructure still needs project
values, image publishing, review, and explicit deployment.

## What is needed (and what is not)

- Google OAuth **client IDs** are required for sign-in. They identify an app
  and are not client secrets. The app currently reads
  `EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID`, `EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID`, and
  `EXPO_PUBLIC_GOOGLE_ANDROID_CLIENT_ID`; the API can verify against multiple
  configured client audiences in `GOOGLE_CLIENT_IDS`.
- No separate API key is currently used by the app/backend. The app uses a
  short-lived, opaque session token issued after Google sign-in.
- Never put a Google client secret, database password, signing key, or other
  server credential in an `EXPO_PUBLIC_*` variable or commit it to Git.
- The repo includes a backend Dockerfile and Cloud Run/Terraform configuration.
  The Terraform uses an existing VPC/subnet and existing Firestore database.

## 1. Run the authenticated app locally

- [ ] Create a Google OAuth **Web application** client in Google Cloud Console.
- [ ] Configure the OAuth consent screen (app name, support email, authorized
  domain if applicable, and test users while the app is in testing).
- [ ] Add the web preview origin, normally `http://localhost:8081`, to the
  OAuth client's authorized JavaScript origins. Set the redirect URI expected
  by Expo Auth Session for the local web flow.
- [ ] Copy `.env.example` to `.env` and set:

  ```dotenv
  EXPO_PUBLIC_API_MODE=live
  EXPO_PUBLIC_API_BASE_URL=http://localhost:8000
  EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID=<Google Web client ID>
  ```

- [ ] Copy `backend/.env.example` to `backend/.env` and set the same Web client
  ID as `GOOGLE_CLIENT_ID`. Keep the local SQLite path for local development.
- [ ] Add the Google account that should be able to sign in to the local
  allow-list. From PowerShell:

  ```powershell
  Set-Location backend
  .\.venv\Scripts\python.exe -m app.cli allowlist add `
    --email owner@example.com --shop-id shop-1 --shop-name "My Shop"
  ```

- [ ] Start the backend from `backend/`:

  ```powershell
  .\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --host 127.0.0.1 --port 8000
  ```

- [ ] Restart Expo from the repository root so it reads the new `.env` values.
  Confirm `/health` responds, complete Google sign-in, and verify an account
  not on the allow-list is denied.

Local HTTP and SQLite are for development only; do not expose this setup to the
public internet.

## 2. Prepare Google sign-in for a release

- [ ] Decide which clients are launching: web, iOS, Android, or a combination.
- [ ] Create a separate Google OAuth client for each released platform:
  Web (production origin), iOS (the final bundle identifier), and Android (the
  final package name and release signing certificate SHA fingerprints).
- [ ] Configure production origins and redirect URIs. Register the production
  domain with Google and complete any OAuth consent-screen verification needed
  for the intended audience.
- [ ] Set backend `GOOGLE_CLIENT_IDS` to the intended Web, iOS, and Android
  client IDs. Confirm the audience of tokens from each platform; do not disable
  audience verification.
- [ ] Store the public platform client IDs in the Expo build environment and
  the allowed verification audience(s) in the backend's configuration.
  Client IDs are not secrets; server-only credentials are.
- [ ] Decide how account onboarding and allow-list administration will work.
  Today users must be manually added with the backend CLI; there is no public
  sign-up or self-service admin UI.

## 3. Deploy the backend and durable database

- [ ] Review `infra/terraform/README.md`; set the GCP project, region, existing
  VPC/subnet names, and label bucket name if overriding its default.
- [ ] Confirm the existing Firestore default database and enable Firestore API.
  Cloud Run uses an attached runtime service account with
  `roles/datastore.user`; do not upload a service-account key.
- [ ] Set `google_client_ids` to every OAuth client ID used by the Expo app,
  keep `SHELF_SENSE_LOCAL_AUTH=false`, and configure an allow-list for each
  real shop/user.
- [ ] Configure browser CORS origins for the production web frontend. CORS is
  not an access-control mechanism; data APIs require Google sign-in and the
  shop allow-list. The mobile app uses its session token.
- [ ] Migrate any existing SQLite shop data with the backend CLI and verify
  Firestore documents before switching clients to the Cloud Run URL.
- [ ] Review and apply the first Terraform plan for Artifact Registry, runtime
  IAM, and private label-image storage; build and push an immutable backend
  image; then review/apply the separate Cloud Run deployment plan.
- [ ] Set the release app's `EXPO_PUBLIC_API_MODE=live` and
  `EXPO_PUBLIC_API_BASE_URL` to the HTTPS Cloud Run URL (not `localhost`).
- [ ] Set resource limits, request timeouts, logging/monitoring, and alerts.
  Review API rate limiting and abuse controls before inviting real users.
- [ ] Plan operational recovery. Firestore is durable and Cloud Storage has
  durable label images, but no scheduled BigQuery analytics/Pub/Sub processing
  is configured by this deployment.

## 4. Publish the client

- [ ] Decide whether launch is web-only, mobile, or both. Web hosting and app
  store distribution are separate release steps.
- [ ] For web, choose a static hosting/deployment target, build with production
  Expo environment variables, attach the production domain, and enforce HTTPS.
- [ ] For iOS/Android, configure final bundle/package identifiers, app icons,
  signing credentials, OAuth client configuration, and store metadata. Build
  and distribute release binaries with the selected Expo/EAS workflow.
- [ ] Confirm builds use `EXPO_PUBLIC_API_MODE=live`; the default in this repo
  is `mock`. These public values are embedded at build time, so rebuild after
  changing them.
- [ ] Verify login, logout, allow-list denial, session expiry, data isolation,
  reconnect/outbox synchronization, and offline behavior on actual release
  builds. Account for the documented limitation that revocation cannot reach a
  disconnected device until it reconnects or its cached session expires.

## 5. Product and operational sign-off

- [ ] Compare F5 forecast/recommendation thresholds and F8 outcome scoring with
  the exact source PRD. Those precise rules remain unconfirmed in this repo.
- [ ] Complete the manual mobile and desktop UI checks listed in `tasks.md`.
- [ ] Decide whether local F10 analytics is sufficient for launch. It currently
  requires running the CLI locally; no hosted nightly scheduler or BigQuery
  export exists.
- [ ] Publish privacy policy, terms, support contact, data retention/deletion
  process, and incident contact information appropriate for the app's users.
- [ ] Confirm who owns production access, user allow-list changes, backups,
  monitoring, incident response, and app-store releases.
- [ ] Run the backend tests and Expo type-check/build in CI, then smoke-test the
  staging deployment before directing users to production.

## Current release blockers at a glance

1. Production Google OAuth client IDs/origins and allow-listed users still need
   to be configured and verified.
2. The Terraform values, image build, migration, plan review, and Cloud Run
   apply have not been performed.
3. Configure CORS to the production web origin and review API abuse controls.
4. Exact F5/F8 PRD rules, analytics scheduling, monitoring, and manual
   release-platform flows still need sign-off.

For local setup commands and API details, see [`backend/README.md`](./backend/README.md).
