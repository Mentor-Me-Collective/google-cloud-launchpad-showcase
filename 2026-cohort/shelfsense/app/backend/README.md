# ShelfSense local API

## Emulated Google-shaped local stack

From the repository root, start the local service stack with:

```powershell
docker compose up --build
```

This starts the FastAPI service, Firestore emulator, Pub/Sub emulator, and a
local Cloud Storage-compatible server. The backend still uses its SQLite
database by default; the other services are available for local integration
testing.

Health endpoints:

```text
FastAPI: http://127.0.0.1:8000/health
Firestore emulator: 127.0.0.1:8080
Pub/Sub emulator: 127.0.0.1:8085
Storage emulator: http://127.0.0.1:4443

Service diagnostics: http://127.0.0.1:8000/health/services
```

The local stack uses `SHELF_SENSE_DATA_BACKEND=sqlite` unless explicitly
configured for Firestore mode. Pub/Sub remains emulator-only.

### Migrating an existing local shop

With Docker Compose running and `FIRESTORE_EMULATOR_HOST` set, copy a shop's
SQLite data into the emulator:

```powershell
cd backend
.\.venv\Scripts\python.exe -m app.cli migrate-firestore --shop-id <SHOP_ID>
```

The command is idempotent: rerunning it overwrites the same Firestore document
paths. It also supports production Firestore using Application Default
Credentials when `SHELF_SENSE_DATA_BACKEND=firestore` and no emulator host is
configured.

This FastAPI service implements the backend for F2, F5, F7, and F8. Production
Firestore is supported for API data and identity. Label photo routes are
disabled. BigQuery and cloud scheduling remain deferred. Google sign-in and
the allow-list are checked by the API even during local development.

## Set up and run

From the repository root in PowerShell:

```powershell
python -m venv backend\.venv
backend\.venv\Scripts\python.exe -m pip install -r backend\requirements.txt
$env:SHELF_SENSE_DB_PATH = (Join-Path $PWD "backend\data\shelfsense.sqlite3")
$env:GOOGLE_CLIENT_ID = "<Google OAuth web client ID>"
Set-Location backend
.\.venv\Scripts\python.exe -m app.cli allowlist add --email owner@example.com --shop-id shop-1 --shop-name "My Shop"
.\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

The allow-list command creates the shop's initial product rows. Do not commit
the database or credentials. The API listens at `http://127.0.0.1:8000`; its
interactive API documentation is at `/docs`.

Configure the Expo app by copying the root `.env.example` to `.env`, setting:

```dotenv
EXPO_PUBLIC_API_MODE=live
EXPO_PUBLIC_API_BASE_URL=http://localhost:8000
EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID=<Google OAuth web client ID>
EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID=<Google OAuth iOS client ID>
EXPO_PUBLIC_GOOGLE_ANDROID_CLIENT_ID=<Google OAuth Android client ID>
```

### Fully local development without Google or GCP

For local-only work, explicitly enable the development email login. This must
not be enabled in a deployed environment:

```powershell
$env:SHELF_SENSE_LOCAL_AUTH = "true"
.\backend\.venv\Scripts\python.exe -m app.cli allowlist add --email owner@example.com --shop-id shop-1 --shop-name "My Shop"
Set-Location backend
.\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

The Expo app uses `EXPO_PUBLIC_LOCAL_AUTH=true` in the ignored `.env.local`
file and signs in with an email from the local allow-list. SQLite remains the
local source of truth; no GCP account, Firestore, BigQuery, or cloud server is
needed for this development path.

Use the host machine's LAN address for a physical phone. Android emulators
typically reach the host through `http://10.0.2.2:8000`. Configure the matching
OAuth client IDs and redirect URI in Google Cloud; the API verifies ID-token
signature, audience, issuer/expiry, and verified email. Existing active
accounts reopen their linked shop. New Google accounts are denied until an
administrator adds them to the allow-list. Disabled and removed accounts
remain blocked on every protected request.

## Authentication and offline use

- First sign-in requires internet, a verified Google account, and an active
  allow-list entry. Google sign-in never creates shops or allow-list entries.
- Returning accounts are matched by Google email and load their existing
  shop. The Firestore allow-list document is the email-to-shop membership
  record and is rechecked for each authenticated request.
- The API issues a random opaque session credential with a 30-day expiry and
  stores only its SHA-256 hash in SQLite locally or Firestore in production.
- Native clients keep the credential in Expo SecureStore. The web preview
  stores it in session storage, which is limited to that browser tab.
- A previously signed-in native device can open cached data offline until the
  session expires. Offline writes remain pending in the app outbox and are
  validated and authorized again by the API on reconnect.
- Revocation cannot reach a disconnected device until it reconnects or its
  cached session expires. Do not use offline cache access as authorization for
  a server write.

## Cloud Run production mode

The backend runs in Firestore mode on Cloud Run and uses its attached runtime
service account for Firestore access. It does not need a service-account key or
a persistent local filesystem. Set
`SHELF_SENSE_DATA_BACKEND=firestore`, `GOOGLE_CLOUD_PROJECT`, and
`GOOGLE_CLIENT_IDS`; leave `FIRESTORE_EMULATOR_HOST` unset.
`GOOGLE_CLIENT_IDS` must include the Web, iOS, and Android OAuth client IDs
used by the frontend.

The public HTTPS endpoint verifies Google sign-in and maps each active,
allow-listed email to its shop. New verified accounts are denied until an
administrator allow-lists them; existing accounts resume their linked shop,
while disabled or removed accounts are denied on every protected request. Do
not enable local email authentication in Cloud Run. The service
uses port 8080 and exposes `/health` for Cloud Run probes. Configure Terraform,
build the container, migrate existing SQLite data, and deploy using the steps
in [`infra/terraform/README.md`](../infra/terraform/README.md).

## API surface

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/health` | Local process health |
| POST | `/auth/google` | Verify Google ID token, require an active allow-list entry, and issue a 30-day session |
| POST | `/auth/demo` | Open the shared demo shop with synthetic history |
| POST | `/auth/logout` | Revoke current API session |
| GET | `/products` | Read shop-scoped products |
| PUT | `/products/{id}` | Update a product's unit cost |
| POST | `/stock-checks` | Validate and append an idempotent stock check |
| POST | `/cards/generate` | Create F5 recommendations for the supplied date |
| POST | `/decisions` | Append an idempotent decision revision and audit snapshot |
| GET | `/decisions` | Read append-only decision history |
| POST | `/outcomes` | Save sold-out/sales/waste observations and derived score |
| GET | `/snapshot` | Read data needed to refresh the client cache |
| GET | `/metrics?from=YYYY-MM-DD&to=YYYY-MM-DD` | Read daily and total metrics |

Protected data routes require `Authorization: Bearer <session>`. `/health`,
Google token exchange, and the shared demo login are public. Requests are
scoped using the authenticated session and current allow-list entry; clients
cannot choose a shop ID.

## Card generation rules

Expected waste compares stock on hand with demand over the days the stock can
still be sold, capped by the product's shelf life. The order recommendation
covers five days until the next delivery, adds a 20% demand buffer, and rounds
up to whole product units. Every card carries an order quantity; stock with
expected waste expiring within one day receives a 20% discount recommendation.

## Tests and local F10 job

From `backend/`:

```powershell
.\.venv\Scripts\python.exe -m pytest tests -q
```

Rebuild daily local KPI rows (safe to rerun):

```powershell
.\.venv\Scripts\python.exe -m app.cli analytics --date 2026-11-08
```

This writes observed daily aggregates and provenance into the SQLite database.
Run this command from a local scheduler at 22:00 in the shop's chosen timezone
when desired. It does not create an operating-system scheduled task. BigQuery
export and Cloud Scheduler remain future work.

## Team Setup Guide: Docker, Emulators, Migration & Smoke Testing

### 1. Prerequisite and Environment Setup
Create and configure your local environment file:
```powershell
cp .env.example .env
```
Ensure your python virtual environment is initialized:
```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
```

### 2. Starting the Emulator Stack
Run all local emulators and the backend container using Docker Compose:
```powershell
docker compose up -d
```
Verify emulator reachability:
```powershell
curl http://localhost:8000/health/services
```
Expected output confirms backend, firestore, pubsub, and storage statuses.

### 3. Data Migration and Verification
To copy an existing SQLite shop's state into the Firestore emulator:
```powershell
.\.venv\Scripts\python.exe -m app.cli migrate-firestore --shop-id <SHOP_ID>
```
To verify document counts in Firestore:
```powershell
.\.venv\Scripts\python.exe -m app.cli verify-firestore --shop-id <SHOP_ID>
```

### 4. Stack Reset Procedure
To reset all emulator data and start completely fresh:
```powershell
docker compose down -v
docker compose up -d
```

### 5. Smoke Testing Flow (Curl)
Run a quick smoke test through the API:
```powershell
# 1. Health check
curl -s http://127.0.0.1:8000/health

# 2. Local authentication (dev mode)
$TOKEN = (Invoke-RestMethod -Uri http://127.0.0.1:8000/auth/local -Method Post -Body '{"email":"owner@example.com"}' -ContentType 'application/json').token

# 3. Read products
Invoke-RestMethod -Uri http://127.0.0.1:8000/products -Headers @{Authorization="Bearer $TOKEN"}

# 4. Record stock check
$body = @{requestId="smoke-001"; productId="p-bread"; units=12; expiryDate="2026-11-20"; date="2026-11-15"} | ConvertTo-Json
Invoke-RestMethod -Uri http://127.0.0.1:8000/stock-checks -Method Post -Body $body -ContentType 'application/json' -Headers @{Authorization="Bearer $TOKEN"}

# 5. Generate action cards
Invoke-RestMethod -Uri http://127.0.0.1:8000/cards/generate -Method Post -Body '{"date":"2026-11-15"}' -ContentType 'application/json' -Headers @{Authorization="Bearer $TOKEN"}
```
