# AquaLoop

**Order. Deliver. Return. Repeat.**

AquaLoop is the order book small water refill businesses never had. Customers keep ordering the way they already do, by text or voice note. Gemini turns each message into a clear order, simple rules decide what is safe, and the owner always has the final say. The demo connects the owner review workflow with driver run sheets and container tracking.

**UN SDG 8 · Decent Work and Economic Growth** · Mentor Me Collective × Google Cloud Launchpad BUILD · Fall 2026

| | |
|---|---|
| **Live app** | https://aqualoop-frontend-1034490093979.us-west1.run.app/welcome |
| **Demo video (4:44)** | [Watch on Google Drive](https://drive.google.com/file/d/1vCivJ9TvJRwy8fWXXm89wegkZt5zw6kU/view?usp=drivesdk) |
| **Presentation deck (8 slides)** | [docs/AquaLoop_Capstone_Deck.pptx](docs/AquaLoop_Capstone_Deck.pptx) |
| **Written summary (3 pages)** | [docs/AquaLoop_Written_Summary.pdf](docs/AquaLoop_Written_Summary.pdf) |
| **Team repository** | https://github.com/mazibukofp/aqualoop (branch `integration/mvp`; original project: https://github.com/Monica4eva/aqualoop) |

> All households, names and orders in the demo are fictional. The demo has no passwords: pick a role and a household on the welcome screen.

---

## Audience

Owners of small water refill and delivery businesses who serve roughly 18 to 40 households each on recurring routes, plus their drivers and the households they deliver to. Many of these businesses deliver 20-litre water jugs, and some also deliver milk and other drinks.

## Problem

We interviewed **10 refill and delivery operators in 5 countries** between 10 and 24 November 2026 (5 in Botswana, 2 in South Africa, and 1 each in Kenya, the UK and the US), serving about 263 households in total. Ten interviews are early signals, not statistics, but the same story came up again and again:

| What we heard | How many |
|---|---|
| Orders arrive as WhatsApp voice notes and texts, often as vague as "send the usual tomorrow" | 9 of 10 |
| Stock and empty containers are tracked by hand, in notebooks, ledgers or whiteboards | 10 of 10 |
| Late changes disrupt the day's planned run | 6 of 10 |
| Reading and decoding messages is the biggest time sink | 5 of 10 |
| Would try AquaLoop (1 maybe, nobody said no) | 9 of 10 |

> "Re-reading threads every morning and worrying that misreading a note will send the wrong jug count." Dispatch owner, Same Day Water, Phoenix

Nobody we spoke to used a dedicated tool. Customers ignored order forms, spreadsheets cost typing time, and delivery software was too heavy or too expensive for refill jugs. Full findings: [docs/AquaLoop_Interview_Report.pdf](docs/AquaLoop_Interview_Report.pdf).

## Why it matters for SDG 8

- **Target 8.2, productivity:** owners get back the hours they spend re-reading messages and reconciling orders.
- **Target 8.3, small business growth:** micro-enterprises can grow past a notebook without buying heavy software.
- **Target 8.4, resource efficiency:** every container that comes back is one the business doesn't have to buy again, and one fewer in landfill.

---

## Solution

One app, three roles, one shared order book.

| Role | What they do | What they get |
|---|---|---|
| **Customer** | Text or speak an order, change a repeat order, skip a week, mark empties ready for pickup | An instant "What we understood" card, upcoming deliveries, and a container ledger with deposits |
| **Owner** | Review pending messages, then approve, edit or reply | A queue where each held message shows what the customer said, what AquaLoop understood, and the exact reason it was held |
| **Driver** | Work the morning or afternoon run | A stop sheet with drops, empties to collect (including damaged ones) and a load sheet. No messages to read |

**Every feature answers an interview finding:**

| What owners told us | What AquaLoop does |
|---|---|
| Orders arrive as messy voice notes and texts | Chat and voice ordering read by Gemini, with a plain summary shown back to the customer |
| "Don't let a tool guess my orders" | Owner checks: unclear, large, late, non-English or unknown-number requests wait for a person. The AI never confirms an order on its own |
| Late changes wreck the run | A 6 PM cutoff, 3 PM reminders the day before, and separate morning and afternoon run sheets |
| Empties never add up | A container ledger per household: delivered, ready for pickup, returned, damaged |

### The user journey

| | |
|---|---|
| ![Welcome screen](docs/screenshots/01-welcome.png) | ![Customer home](docs/screenshots/02-customer-home.png) |
| **1. Pick a role and household** | **2. Customer home:** repeat orders and empties at a glance |
| ![Chat with Gemini](docs/screenshots/03-chat-gemini.png) | ![Risky order held](docs/screenshots/04-risky-order-held.png) |
| **3. Order by chat:** Gemini shows what it understood | **4. A risky party order is held for the owner** |
| ![Owner checks](docs/screenshots/05-owner-checks.png) | ![Containers](docs/screenshots/06-containers.png) |
| **5. Owner checks:** four plain reasons, one-tap approval | **6. Containers:** empties marked ready for pickup |
| ![Driver stop](docs/screenshots/07-driver-stop.png) | ![Deliveries updated](docs/screenshots/09-deliveries-updated.png) |
| **7. Driver stop sheet:** drops and empties collected | **8. The customer's Thursday delivery now shows 3 × 20L** |

---

## Google Cloud and NVIDIA integration

![Architecture](docs/screenshots/architecture.png)

*Original architecture diagram; the December 1 update adds live Nemotron verification and frontend request controls as described below.*

**Design rule: the AI reads, the rules decide, and the owner approves.**

| Layer | Service | What it does |
|---|---|---|
| Frontend | Expo + React Native (web build) on **Cloud Run** (`aqualoop-frontend`, us-west1) | One app for all three roles. An Express proxy uses the frontend's service account to get an ID token for the private API; the browser never calls the database or the AI directly |
| API | **Hono** on a private **Cloud Run** service (`aqualoop-api`) behind Cloud Run IAM | Receives messages and voice notes, creates and updates orders, records owner decisions |
| Language AI | **Gemini on Vertex AI** (`@google/genai` SDK) | Turns free text into structured JSON: intent, products, returns, date phrase, run, scope, confidence and a summary. Validated with Zod. A failed parse returns an error, never a guessed order |
| Voice | Browser recording → WAV → `/api/transcribe` (Gemini) | Up to 60 seconds; too-short clips are rejected. The transcript goes through the same parser and rules. The app does not store the audio |
| Database | **Cloud SQL** for PostgreSQL 18.6 (`aqualoop-postgres`, schema `aqualoop`) | Households, orders, delivery runs and container returns. A scoped app user whose password is held in **Secret Manager** |
| Build | **Cloud Build** → **Artifact Registry** → Cloud Run | Pushes to `integration/mvp` build and deploy the backend image |
| Analytics | **Looker Studio** + Google Sheets | [Operations dashboard](https://datastudio.google.com/reporting/5b3ff7fc-ed87-48ee-84be-403036c90198/page/Wo6DG) for demand, deliveries, container recovery and alerts ([practice workbook](https://docs.google.com/spreadsheets/d/1NPiE9W7k_PaX_UrJfw_I2DFCDhMEALpR0vqJyB_TBf8/edit?usp=drivesdk)) |

### Business rules

After Gemini reads a message, the app applies rule codes **R1 to R13** (for example R1 not sure enough, R2 unclear message, R4 unknown number, R5 unusually large, R6 after the cutoff, R7 not in English, R9 complaint, R10 no run that day, R13 stock or van full). Anything that triggers a rule waits in Owner checks with its reason code. Gemini's instructions come from our intake spec ([docs/AquaLoop_Intake_and_Order_Book_Handover.pdf](docs/AquaLoop_Intake_and_Order_Book_Handover.pdf)), which starts with "never guess."

### NVIDIA

AquaLoop uses **Gemini on Vertex AI** for structured order extraction and **NVIDIA Nemotron 3.5 Bolt E4B** (`nvidia/nemotron-3.5-bolt-e4b`) for independent secondary verification. Live inference was activated and tested on 1 December 2026. Enable the NVIDIA second check in Settings to use it. Nemotron compares the original customer message with Gemini's extracted order, checking intent, quantities, products, returns and delivery details. When verification disagrees or is unavailable, the enabled verification path flags R11 for owner review. Cloud orders are saved pending owner approval.

The NVIDIA API credential is stored in Secret Manager and accessed by the backend service account; it is not embedded in the browser. The public frontend proxy limits general API requests to 60 per minute and AI requests to 10 per minute per client IP key per instance, with at most three concurrent AI requests per instance. These are demo safeguards, not distributed rate limits or a guaranteed spending cap.

### API endpoints

| Method and path | Purpose |
|---|---|
| `GET /health` | Service health |
| `GET /api/households` | List households |
| `GET /api/orders` | List saved orders |
| `GET /api/delivery-runs` | List delivery runs |
| `GET /api/container-returns` | List container returns |
| `POST /api/parse-order` | Gemini structured reading of a message |
| `POST /api/transcribe` | Gemini transcription of a voice note |
| `POST /api/orders` | Validate and save a pending order |
| `PATCH /api/orders/:id` | Approve, reject or edit a pending order |

### Data model

Four tables in the `aqualoop` schema: `households`, `orders`, `delivery_runs` and `container_returns` ([full schema](docs/AquaLoop_Database_Schema.csv)). The database enforces the business rules too: intent must be one of the allowed values, confidence must sit between 0 and 1, damaged containers can never exceed those returned, and each date holds one morning and one afternoon run. Migration `001_order_integration.sql` adds product line items, return details and a unique request ID, so repeated submissions using the same request ID are rejected. The application also checks recent duplicate messages within a household; this is not a database-wide guarantee against duplicate message content.

---

## Setup and run

### Option 1: Use the live app (no setup)

Open https://aqualoop-frontend-1034490093979.us-west1.run.app/welcome, pick **Customer**, **Owner** or **Driver**, choose a household, and tap **Continue**. Try:

1. As a Customer, open **Start a chat** and send "This week make it 3 instead of 2."
2. Switch to **Owner** and approve it in **Owner checks**.
3. Switch back to the Customer and open **Deliveries**: Thursday now shows 3 × 20L.

### Option 2: Run locally

Requirements: Node.js and npm, and the Google Cloud CLI (`gcloud`) for cloud mode.

```bash
npm install

# Local demo mode, with seeded fictional data and no cloud services
npx expo start --web
```

**Cloud mode**, using the deployed private API (requires access to the team's Google Cloud project). Run these in two terminals:

```bash
# Terminal 1: proxy the private Cloud Run API to your machine
gcloud auth login
gcloud run services proxy aqualoop-api --region=us-west1 --port=8082

# Terminal 2: point the app at the proxy
export EXPO_PUBLIC_USE_CLOUD=true
export EXPO_PUBLIC_CLOUD_API_URL=http://127.0.0.1:8082
npx expo start --web --clear
```

On Windows PowerShell, use `$env:EXPO_PUBLIC_USE_CLOUD="true"` and `$env:EXPO_PUBLIC_CLOUD_API_URL="http://127.0.0.1:8082"` instead of `export`.

### Database

Create the schema and tables with PostgreSQL 18, then apply the migration:

```bash
psql -d AquaLoop -f src/database/AquaLoop_Create_Tables.sql
psql -d AquaLoop -f database/migrations/001_order_integration.sql
```

### Deploying your own copy

1. **Backend:** deploy the Hono API (`backend/api-service/`) to Cloud Run with a dedicated service account. Give it a scoped Cloud SQL user whose password is stored in Secret Manager, and access to Vertex AI. Set `GEMINI_MODEL` to an available Vertex AI model (the tested deployment used `gemini-3.8-flash`). For secondary verification, configure `NVIDIA_API_KEY` through Secret Manager and set `NVIDIA_MODEL=nvidia/nemotron-3.5-bolt-e4b`. The NVIDIA endpoint defaults to `https://integrate.api.nvidia.com/v1`. Configure Cloud SQL connectivity and database settings for your own environment.
2. **Frontend:** build the web export with `EXPO_PUBLIC_USE_CLOUD=true` and `EXPO_PUBLIC_CLOUD_API_URL=/backend`, then deploy it with the Express proxy in its own Cloud Run service. Set `BACKEND_URL` to the API's URL.

Keep API keys and passwords in Secret Manager or environment settings. Never commit them to the repository.

---

## Testing

| Test | Result |
|---|---|
| Rule engine (local Test Lab, `src/features/aqua/utils/test-lab.ts`) | **25 of 25 passed** on intent, routing and owner-review rules, including duplicates, incomplete requests, complaints and stock limits |
| Cloud API and database | Health check passes; all 20 households served from Cloud SQL; duplicate request IDs rejected; approvals, rejections and edited approvals saved |
| Recorded end-to-end run (28 Nov) | A chat change was demonstrated through customer, owner and driver views, including owner approval |
| Voice | A voice order (five 20L containers on 5 December, afternoon) was transcribed, saved as order 15 and confirmed |
| Live Gemini safety | A 10-container next-day party order was held with four flags: not sure enough, unusually large, after the cutoff, no run that day |

| NVIDIA verification (1 Dec) | Six logged checks: four agreements and two disagreements, including isolated and live tests |
| Live R11 and persistence (1 Dec) | Orders 34 and 36 saved with the requested quantities and dates; incomplete order 35 saved with no quantity and R1, R8 and R11 for owner review |
| Frontend v7 rate limiting (1 Dec) | Ten invalid requests returned HTTP 400; the next two returned HTTP 429. No AI inference was needed for this test |

### Known limitations

We tested our own app hard and wrote down what we found:

- **Reset demo** uses a native alert that browsers don't show, so it does nothing on the web.
- Sending a chat message moves the demo clock to real time, which shifts "today" and "tomorrow."
- Pressing **Enter** in the chat sometimes doesn't send the message; the send button always works.
- **Skip** on the Deliveries screen has no effect yet, and some state (skips, standing orders, parts of the ledger) is still stored in the browser rather than Cloud SQL.
- Voice notes with only background noise can be transcribed as invented words. Gemini then marks them "unclear," so they go to the owner, but a speech check before upload is still needed.
- The public demo has no end-user logins or enforced end-user role authorization. The backend stays private behind Cloud Run IAM, but allowed proxy endpoints are publicly accessible. Rate limits and concurrency controls are per instance; distributed abuse protection and client IP handling require further validation. Use fictional data only. Delivery-run assignment, cross-device synchronization and server-side rule enforcement are not complete.

## Next steps

- **Next 30 days:** add logins and role authorization for owners and drivers; strengthen API abuse protection; connect remaining screens to Cloud SQL; run the 30-message acceptance suite against live Gemini and Nemotron.
- **Pilot:** one refill operator in Gaborone, one route. Measure owner admin time, driver call-backs, on-time drops and empties returned, before and after.
- **Long term:** WhatsApp Business intake, more languages and route planning, so more refill businesses can grow without more paperwork.

## What we learned

1. **Owners want control, not a smarter AI.** So AquaLoop reads and flags, and never decides on its own.
2. **Write down every bug.** Testing our own app found real issues, and we logged each one above instead of hiding it.
3. **Trust is the product.** A small business will only use what it can rely on.

---

## Team

| Team member | Track | Contributions |
|---|---|---|
| **Rishik Ram** | Team Lead | Coordination and workstream planning, integration follow-up, live app testing and bug log, written summary, presentation deck and demo video |
| **Monica Dube-Sekhwela** | AI Cloud Leader | Newly prototype, customer interviews, intake and order book spec, Gemini instructions, rules R1 to R11, 30 test messages, business case |
| **Phumelele Mazibuko** | Cloud Engineering | Local and Cloud SQL databases, Hono API, Gemini text and voice processing, owner review persistence, Cloud Run deployment, Cloud Build CI/CD, NVIDIA Nemotron integration and live verification, API rate limiting and concurrent request controls, technical report |
| **Landy Ernide Cadet** | Cloud Data Analytics | Database-to-KPI mapping, practice data, data quality checks, Looker Studio operations dashboard |
| **Sydney White** | Cloud Cybersecurity | Authentication and privacy review, data retention sign-off, auth and secret hardening, integration merges |

## Documentation

| Document | What's in it |
|---|---|
| [Written summary](docs/AquaLoop_Written_Summary.pdf) | Research, solution, implementation plan, timeline, resources, risks, testing and next steps (3 pages) |
| [Presentation deck](docs/AquaLoop_Capstone_Deck.pptx) | 8 slides with speaker notes |
| [Interview report](docs/AquaLoop_Interview_Report.pdf) | 10 operator interviews in 5 countries |
| [Intake and order book handover](docs/AquaLoop_Intake_and_Order_Book_Handover.pdf) | Gemini instructions, business rules and the 30 test messages |
| [Technical report](docs/AquaLoop_Final_Technical_Report.docx) | Architecture, infrastructure, API, deployment and test evidence |
| [Database schema](docs/AquaLoop_Database_Schema.csv) | Every table and column |

## Application source code

The application source is included in the [app/](app/) directory. Run application setup commands from that directory. Backend and frontend deployment paths are relative to app/.
