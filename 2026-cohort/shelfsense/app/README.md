# ShelfSense

ShelfSense helps grocery and retail owners cut perishable food waste and stockouts. Each day the shop owner:

1. **Conducts a stock check**: Counts on-shelf units and records the earliest expiry date manually.
2. **Reviews actionable recommendations**: Each product card displays forecast demand, an order recommendation through the next delivery, days-to-expiry, units on hand, confidence, reason, and estimated waste.
3. **Makes a decision**: Approves, skips, or edits the recommended action (Discount, Order, Move to Front, Hold). Decision revisions are recorded with an append-only audit trail.
4. **Logs next-day outcomes**: Records whether the product sold out, actual units sold, and units wasted. Outcome ratings (`right`, `too_much`, `too_little`, `mixed`) are derived from these observations.
5. **Monitors business impact**: The **Impact** tab tracks total money saved, kilograms of waste diverted, stockouts prevented, and prediction accuracy over time.

---

## Submission Quick Start

1. Install Node dependencies: `npm install`.
2. Copy `.env.example` to `.env`.
3. Use the demo default: `EXPO_PUBLIC_API_MODE=mock`.
4. Start the app: `npx expo start`, then press `w` for web.
5. Choose **Try Demo Account** on the welcome screen.

---

## Team Setup & Getting Started

ShelfSense can be run in two ways depending on what you are working on:
- **Mock Mode (Default)**: Instant in-browser/device testing with 28 days of deterministic synthetic sample data. No backend or database setup needed.
- **Live Local Stack**: Full FastAPI backend with SQLite or Google Cloud emulators (Firestore, Pub/Sub, Cloud Storage).

---

### Option A: Run the Expo App in Mock Mode (Quickest)

Ideal for frontend feature work, styling, and UI walkthroughs.

1. **Install dependencies**:
   ```bash
   npm install
   # or with bun: bun install
   ```

2. **Configure your environment**:
   Create a `.env` file from the example:
   ```bash
   cp .env.example .env
   ```
   Ensure `EXPO_PUBLIC_API_MODE=mock` (this is the default).

3. **Start the Expo development server**:
   ```bash
   npx expo start
   # or with bun: bunx expo start
   ```

4. **Launch the app**:
   - Press `w` for the Web preview.
   - Press `i` for iOS Simulator or `a` for Android Emulator.
   - Or scan the QR code using the Expo Go app on a physical device.

5. **Instant Demo Access**:
   - On the Welcome screen, tap **"Try Demo Account"** to immediately open the app with 28 days of pre-seeded inventory, past decisions, outcomes, and active recommendation cards.

---

### Option B: Run with the Local Docker Emulator Stack (Recommended for Full Stack)

Ideal for testing backend APIs, Google Cloud emulators, offline sync, and migrations.

#### 1. Start the Emulator Stack
From the project root:
```bash
docker compose up -d
```
This starts:
- **FastAPI Backend**: `http://localhost:8000` (docs at `http://localhost:8000/docs`)
- **Firestore Emulator**: `localhost:8080`
- **Pub/Sub Emulator**: `localhost:8085`
- **Cloud Storage Emulator (fake-gcs-server)**: `http://localhost:4443`

Verify service health:
```bash
curl http://localhost:8000/health/services
```

#### 2. Configure the Frontend for Live Mode
In `.env`:
```dotenv
EXPO_PUBLIC_API_MODE=live
EXPO_PUBLIC_API_BASE_URL=http://localhost:8000
EXPO_PUBLIC_LOCAL_AUTH=true
```
*(For physical devices, replace `localhost` with your computer's local network IP address, e.g., `http://192.168.1.50:8000`).*

Restart Expo (`npx expo start -c`) so the new environment variables take effect.

#### 3. Log In to the App
- On the Welcome screen, tap **"Try Demo Account"** to automatically connect to the pre-seeded demo shop (`demo@shelfsense.app`).
- Or use local email sign-in with `owner@example.com` (or create a new local shop).

---

### Option C: Run Backend Locally (Without Docker)

If you prefer to run the Python backend directly on your machine:

1. **Set up Python Virtual Environment**:
   ```powershell
   # Windows PowerShell
   cd backend
   python -m venv .venv
   .\.venv\Scripts\python.exe -m pip install -r requirements.txt
   ```
   ```bash
   # macOS / Linux
   cd backend
   python3 -m venv .venv
   source .venv/bin/activate
   pip install -r requirements.txt
   ```

2. **Run Backend Tests**:
   ```powershell
   .\.venv\Scripts\python.exe -m pytest tests -q
   ```

3. **Allow-list a Local Development User**:
   ```powershell
   .\.venv\Scripts\python.exe -m app.cli allowlist add --email owner@example.com --shop-id shop-1 --shop-name "My Shop"
   ```

4. **Start the API Server**:
   ```powershell
   $env:SHELF_SENSE_LOCAL_AUTH = "true"
   .\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
   ```

---

## Environment Variables Reference

| Variable | Default | Purpose |
| --- | --- | --- |
| `EXPO_PUBLIC_API_MODE` | `mock` | `mock` (in-app demo server) or `live` (FastAPI backend). |
| `EXPO_PUBLIC_API_BASE_URL` | `http://localhost:8000` | Backend API URL for live mode. |
| `EXPO_PUBLIC_LOCAL_AUTH` | `false` | Enables password-free local email login in development. |
| `EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID` | | Google OAuth Web Client ID for production Google login. |
| `EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID` | | Google OAuth iOS Client ID. |
| `EXPO_PUBLIC_GOOGLE_ANDROID_CLIENT_ID` | | Google OAuth Android Client ID. |

For Cloud Run, configure `GOOGLE_CLIENT_IDS` with the OAuth client IDs accepted
by the backend, `SHELF_SENSE_DATA_BACKEND=firestore`, and
`STORAGE_BACKEND=gcs`. See [`infra/terraform/README.md`](./infra/terraform/README.md)
for backend-only deployment setup.

---

## Key CLI Tools (Backend)

Run these from the `backend/` directory using your virtualenv:

- **Rebuild Daily KPI aggregates**:
  ```bash
  python -m app.cli analytics --date 2026-11-15
  ```
- **Migrate an SQLite shop to Firestore emulator**:
  ```bash
  python -m app.cli migrate-firestore --shop-id shop-1
  ```
- **Verify migrated Firestore document counts**:
  ```bash
  python -m app.cli verify-firestore --shop-id shop-1
  ```
- **Consume Pub/Sub events with retry/DLQ**:
  ```bash
  python -m app.cli consume-events
  ```
- **Export aggregates to BigQuery format**:
  ```bash
  python -m app.cli export-bigquery --date 2026-11-15
  ```

---

## Resetting Data

- **Reset Mock Mode Data**: Open the in-app **Settings** tab and tap **"Reset demo data"**.
- **Reset Docker Emulator Stack**:
  ```bash
  docker compose down -v
  docker compose up -d
  ```

---

## Running CI & Automated Checks Locally

Before opening a pull request, run:

1. **Frontend Typecheck**:
   ```bash
   npx tsc --noEmit
   ```
2. **Backend Test Suite (76 tests)**:
   ```bash
   cd backend
   pytest tests -q
   ```
3. **CI Pipeline**:
   The GitHub Actions workflow in [`.github/workflows/ci.yml`](./.github/workflows/ci.yml) automatically runs backend unit/integration tests, `pip-audit`, Bandit SAST security scans, Docker builds, and TypeScript checks on every push and pull request.

---

## Project Structure

```text
src/
  app/            Expo Router routes and layout navigation
  screens/        App screens (Action Cards, Stock Check, Next Day, Impact, History, Settings, Welcome)
  components/     Shared UI components (HeroBand, ActionCardView, Charts, PillButton, etc.)
  services/api.ts Centralized API client and mock/live routing
  data/mock/      Mock server, seed generator (28 days), and product profiles
  store/          Zustand store (auth, sync outbox, optimistic mutations, metrics)
  types/          TypeScript data models and store interfaces
  utils/          Validation and outcome scoring helpers
backend/
  app/            FastAPI app, routes, domain logic, identity, Firestore/PubSub/Storage adapters
  tests/          Comprehensive test suite (API, Auth, Domain, Firestore, Offline Sync, Timezones)
  data/           Local SQLite database location
docker-compose.yml Local emulator stack (FastAPI, Firestore, Pub/Sub, fake-gcs-server)
```
