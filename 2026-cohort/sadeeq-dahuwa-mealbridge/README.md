# MealBridge — Voice-Driven Care Dispatch & Meal Coordination

[![UN SDG 3](https://img.shields.io/badge/UN%20SDG-3%20Good%20Health%20%26%20Well--Being-2e7d32.svg)](https://sdgs.un.org/goals/goal3)
[![Google Cloud](https://img.shields.io/badge/Google%20Cloud-Gemini%202.5%20Flash%20%7C%20Cloud%20Run-4285F4.svg)](https://cloud.google.com/)
[![NVIDIA NIM](https://img.shields.io/badge/NVIDIA-NIM%20Whisper%20%26%20Safety-76B900.svg)](https://build.nvidia.com/)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

> **Voice updates in, human-approved dispatch actions out, and a verified welfare contact trail so no older adult's meal is forgotten.**

Built for **Mentor Me Collective's Google Cloud Launchpad (GCLP) BUILD Showcase** under **UN Sustainable Development Goal 3 (Good Health and Well-Being)**.

---

## 🧠 What MealBridge Does (and Why It Matters)

Community meal delivery programs rely on volunteer drivers. When a driver has a mid-route emergency — like a car breakdown at noon — dispatchers scramble across phone calls, spreadsheets, and text threads to reassign stops before hot meals cool and homebound older adults are left waiting without notice.

**The Noon Cancellation Benchmark:**
1. At **12:00 PM**, Volunteer **V01** (Marcus, 20 scheduled stops) reports a vehicle breakdown via voice note.
2. MealBridge transcribes and parses the update with schema-validated confidence scoring.
3. Affected stops transition to `at_risk` while preserving **Single Ownership** (`V01` remains accountable until approved reassignment).
4. A deterministic reassignment engine scores eligible backup volunteers (`V02`–`V10`, 18 total spare slots) on zone affinity, capacity, and mobility/dietary constraints — escalating the remaining 2 uncovered stops directly to the **Dispatcher** (`needs_escalation`).
5. With **1-click dispatcher approval**, stops migrate to new owners and MealBridge generates calm, plain-language **older-adult phone, SMS, and voicemail scripts** (reassuring recipients with zero urgency pressure).
6. Each stop can only reach `closed` once **both** a `delivery_outcome` and a `contact_outcome` are recorded in an immutable append-only event log.

---

## ☁️ Google Cloud & NVIDIA Architecture

| Layer | Service / Tool | Role in MealBridge |
|---|---|---|
| **Multimodal AI Parsing** | **Google Gemini 2.5 Flash** (`google-genai` SDK) | Converts raw volunteer voice transcripts into schema-validated `VoiceUpdate` actions with confidence gating and ambiguity detection. |
| **Compute & API Hosting** | **FastAPI on Google Cloud Run** (`Dockerfile`, `uvicorn`) | Stateless containerized web dashboard and REST API (`/api/voice-intake`, `/api/approve-all`, `/api/simulate-delivery`, `/api/audit`). |
| **Speech-to-Text & Safety** | **NVIDIA NIM** (`nvidia/whisper-large-v3` + Llama 3.3 / Nemotron patterns) | High-accuracy audio transcription via OpenAI-compatible NIM endpoint plus dietary/mobility constraint verification. |
| **Offline Determinism** | `SidecarTranscriber` & `RulesBasedFallbackParser` | Zero-network fallback guaranteeing repeatable CI, `pytest`, and live demos even without API keys. |
| **Persistence & Audit** | **SQLite** (local/container) + append-only `dispatch_events` | ACID stop ownership state machine and immutable event lineage compatible with BigQuery / Cloud Storage export. |

```mermaid
flowchart LR
    V["Volunteer Voice Note (.wav / text)"] --> T["Transcriber\n(NVIDIA NIM Whisper / Sidecar)"]
    T --> P["Intent Parser\n(Gemini 2.5 Flash / Rules Fallback)"]
    P -->|"confidence < 0.80 or injection"| Q["Dispatcher Confirmation Queue\n(No Silent Mutation)"]
    P -->|"confidence >= 0.80"| SM["Stop State Machine\n(at_risk + Event Log)"]
    SM --> R["Reassignment Engine\n(Capacity + Zone + Safety Rules)"]
    R -->|"Human Approval"| A["Dispatcher 1-Click Approve\n(reassigned / needs_escalation)"]
    A --> C["Older-Adult Contact Scripts\n(Phone / SMS / Voicemail)"]
    C --> CL["Dual-Outcome Closure\n(delivery_outcome + contact_outcome)"]
```

---

## 🛡️ Non-Negotiable System Invariants

1. **Single Ownership (`0` orphans, `0` double owners):** Every non-closed stop has exactly one owner (a volunteer or `dispatcher`).
2. **Append-Only Event Trail:** Every state transition records an immutable `DispatchEvent` (`who`, `from_status`, `to_status`, `why`, `source_update_id`, `timestamp`).
3. **Dual-Outcome Closure:** A stop cannot transition to `closed` without both `delivery_outcome` and `contact_outcome`.
4. **Confidence & Injection Guardrails:** Parses with confidence `< 0.80`, ambiguities, or prompt-injection attempts route to `/api/confirmations` without mutating stops.
5. **Explicit Escalation Fallback:** When spare volunteer capacity is exhausted (e.g., 2 stops beyond the 18 backup slots), stops assign to `dispatcher` as `needs_escalation`.
6. **100% Synthetic Data:** All volunteer/recipient names, `+1-555-01xx` phone numbers, and street addresses in `data/seed/` are completely fictional.

---

## ⚙️ Setup & Run Instructions

### Prerequisites
- Python **3.12+**
- Optional for live AI calls: `GEMINI_API_KEY` and/or `NVIDIA_API_KEY` (the app runs fully offline via deterministic fallbacks if unset)

### 1. Install & Run Locally
```bash
# Clone the repository
git clone https://github.com/sadeeqdahuwa/mealbridge.git
cd mealbridge

# Create virtual environment and install dependencies
python -m venv .venv
# Linux/macOS: source .venv/bin/activate
# Windows PowerShell: .venv\Scripts\Activate.ps1
pip install -r requirements.txt

# Optional: configure API keys
cp .env.example .env

# Start the Dispatcher Hub
python run.py
# Open http://127.0.0.1:8000
```

### 2. Run Verification & Noon Cancellation Drill
```bash
# Run all unit, lifecycle, web API, and end-to-end Noon Drill tests
pip install pytest
pytest -v

# Run the Data Quality Auditor CLI (checks all 26 seed stops & detects duplicate S26)
python scripts/check_data.py
```

### 3. Run with Docker / Deploy to Google Cloud Run
```bash
docker build -t mealbridge .
docker run -p 8080:8080 -e GEMINI_API_KEY=$GEMINI_API_KEY mealbridge
```
Or deploy directly to Cloud Run:
```bash
gcloud run deploy mealbridge --source . --platform managed --allow-unauthenticated
```

---

## 📁 Project Structure

```text
mealbridge/
├── api/index.py                  # ASGI / serverless entrypoint
├── data/seed/                    # Synthetic seed dataset (10 volunteers, 26 stops)
├── docs/                         # Scope, plan, measures, decisions, architecture
├── scripts/
│   ├── seed_data.py              # Deterministic synthetic dataset generator
│   └── check_data.py             # Data Quality Auditor CLI
├── src/
│   ├── comms/contact_scripts.py  # Plain-language older-adult phone/SMS/voicemail scripts
│   ├── dispatch/reassign.py      # Deterministic reassignment scoring & safety rules
│   ├── intake/
│   │   ├── transcriber.py        # Transcriber ABC (Sidecar + NVIDIA NIM Whisper)
│   │   └── parser.py             # Parser ABC (Gemini 2.5 Flash + Rules fallback)
│   ├── lifecycle/
│   │   ├── state_machine.py      # Transition graph & invariant enforcement
│   │   ├── database.py           # SQLite persistence & append-only event log
│   │   ├── auditor.py            # Data integrity & duplicate detection auditor
│   │   └── default_data.py       # Serverless-safe in-memory seed fallback
│   ├── models/entities.py        # Pydantic domain models
│   └── web/
│       ├── app.py                # FastAPI routes & dispatcher dashboard
│       ├── templates/index.html  # Interactive Tailwind dispatcher board
│       └── embedded_template.py  # Zero-disk-dependency template fallback
├── tests/                        # Pytest suite (lifecycle, voice, web app, noon drill)
├── Dockerfile                    # Cloud Run container definition
├── main.py                       # Root ASGI export
├── pyproject.toml                # Project metadata & pytest configuration
├── requirements.txt              # Python dependencies
├── run.py                        # Local Uvicorn dev runner
└── LICENSE                       # MIT License
```

---

## 👥 Team Lanes

- **Sadeeq Dahuwa** — Dispatch Architecture, Voice Intake, Reassignment Engine & Evaluation
- **Vuyolwetu Ndinisa** — Team Coordination, Data Protection & Privacy Rules
- **Adenibiya** — Data Quality Auditing, Metrics & Targets (`scripts/check_data.py`)
- **Omotayo** — Access Control Review & Older-Adult Care Communication Standards

---

## 🔮 Future Ideas (For the Next Cohort)

1. **Cloud SQL / Firestore + GCS Pipeline:** Persist `dispatch_events` directly to BigQuery and archive raw volunteer voice memos in Google Cloud Storage buckets with lifecycle retention policies.
2. **Interactive Confirmation Queue UI:** Add a dedicated dispatcher modal in `index.html` to edit and approve low-confidence parses from `/api/confirmations` in 1 click.
3. **Volunteer Mobile PWA / SMS Push:** Notify backup volunteers over Twilio / Firebase Cloud Messaging when a stop is reassigned to them, with 1-tap `ACCEPT` and `Mark Delivered` actions.
4. **Multilingual Older-Adult Contact Scripts:** Use Gemini to generate compassionate scripts in Spanish, Hausa, Yoruba, or Zulu matching recipient language preferences while enforcing reading-level checks.
5. **Route Time-Window Optimization:** Integrate Google Maps Routes API to compute travel-time-aware candidate scoring on top of zone affinity and spare capacity.

---

## 📄 License

This project is licensed under the [MIT License](LICENSE).
