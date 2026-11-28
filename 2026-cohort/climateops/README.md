# ClimateOps: SDG 13 Extreme Heat Readiness MVP

> **Status (28 Nov 2026):** Live on **Google Cloud** (Cloud Run, Firestore, Cloud Storage, Secret Manager, Cloud Scheduler) with **NVIDIA NIM** (Nemotron 3.5 for cited briefs, Nemotron Super VL for the photo check). 108 automated tests passing.

## Demo Video, Deck & Summary
- **Recorded Walkthrough Video (under 5 min):** [Watch on YouTube](https://youtu.be/_WyRHUPcL2w) · [climateops_walkthrough.mp4](docs/09-submission/climateops_walkthrough.mp4)
- **Presentation Deck (8 slides):** [ClimateOps_Deck.pdf](docs/09-submission/ClimateOps_Deck.pdf)
- **Written Summary (3 pages):** [ClimateOps_Summary.pdf](docs/09-submission/ClimateOps_Summary.pdf)
- **Live Production URL:** [https://climateops-api-4twvqq3jta-uc.a.run.app](https://climateops-api-4twvqq3jta-uc.a.run.app)

ClimateOps helps a time-constrained facility manager in Mott Haven/Melrose, South Bronx, turn National Weather Service (NWS) heat alerts into a prioritized, evidence-cited readiness brief, obtain **human manager approval**, assign due-dated tasks, collect proof of completion, and review the event history.

![Console with an NVIDIA-written brief](docs/assets/console-ai-brief.png)
*Real screenshot of the deployed console on DEMO data with a SIMULATED heat alert, showing a cited brief written by NVIDIA NIM. Google Cloud evidence: [Cloud Run](docs/assets/gcp-cloud-run.png), [Firestore](docs/assets/gcp-firestore.png), [Secret Manager](docs/assets/gcp-secret-manager.png), [Cloud Scheduler](docs/assets/gcp-cloud-scheduler.png).*

## Audience, problem and SDG
- **Audience:** facility managers with limited staff responsible for several sites (persona is an assumption until user testing).
- **Problem:** extreme heat is New York City’s deadliest weather hazard, and Mott Haven and Melrose rate 5 of 5, the highest, on the city’s Heat Vulnerability Index. The gap is coordination: heat warnings don’t say which building needs help first, priorities are unclear, and there is no proof the work was done. See [problem evidence](docs/01-research/problem-evidence.md) for sources and what is not yet known.
- **SDG 13 (Climate Action):** the United Nations Sustainable Development Goal on climate action. ClimateOps supports **target 13.1**, strengthening resilience and adaptive capacity to climate-related hazards, by helping community facilities prepare for extreme heat. We do not claim lives saved.
- **Scope:** heat only; 6 verified public South Bronx sites plus 2 demo sites; two fictional demo organizations. Out of scope: real emergency dispatch, unverified building conditions, other hazards.

## Solution
ClimateOps turns a heat warning into a ranked, approved and verified readiness plan.

```mermaid
flowchart TB
    subgraph prep ["Prepare"]
        direction LR
        A["1. Heat alert<br/>National Weather Service"] --> B["2. Rank facilities<br/>fixed 0–100 score, no AI"] --> C["3. AI brief<br/>NVIDIA, every claim cited"]
    end
    subgraph act ["Approve and act"]
        direction LR
        D{"4. Manager<br/>approves?"} -- "Yes" --> E["5. Tasks assigned<br/>owners + deadlines"] --> F["6. Staff upload<br/>photo proof"] --> G["7. Manager verifies<br/>every step logged"]
    end
    prep --> act
    classDef step fill:#FFFFFF,stroke:#B7C2BC,color:#0F1714
    classDef gate fill:#E8F7F0,stroke:#10B981,color:#0F1714
    class A,B,C,E,F,G step
    class D gate
    style prep fill:#F4F6F4,stroke:#E5E9E6,color:#526059
    style act fill:#F4F6F4,stroke:#E5E9E6,color:#526059
```

1. **Heat alert:** the app pulls National Weather Service heat alerts for the area.
2. **Rank facilities:** a fixed formula (no AI) scores each site from 0 to 100, and shows why.
3. **AI brief:** NVIDIA writes a readiness brief; every claim must cite a source, or a labelled template is used instead.
4. **Manager approves:** the manager reviews and approves the exact version. Edits send it back for approval.
5. **Tasks assigned:** only after approval, with owners and deadlines.
6. **Photo proof:** staff upload a photo; an AI photo check gives a second opinion.
7. **Manager verifies:** the manager signs off, and every step is recorded.

**How the priority score works**

| Factor | Weight |
|---|---|
| Heat warning level | 30% |
| Vulnerable users (older adults, children) | 25% |
| No working AC | 20% |
| People on site | 15% |
| Low staffing | 10% |

The weights add up to 100%, giving each facility a score from 0 to 100. Missing or out-of-date data is flagged and lowers the confidence shown; it is never treated as good news.

**Hard rule:** no task can be created until an authorized manager approves the exact brief version. It is enforced by the API (`backend/app/services.py::create_tasks`) and covered by automated tests, not just by the screen. See [approval workflow](docs/02-product/approval-workflow.md).

## Interfaces

1. **Web console (`web/`):**
   - The main app for managers and staff, served by Cloud Run at `/`.
   - **Heat What-If Preview:** A temperature slider (80°F to 115°F) shows how the ranking could shift as heat rises. It is an illustrative preview in the browser; the official ranking comes from the server's fixed scoring formula.
   - **NVIDIA NIM Integration:** Generates cited, grounded readiness briefs via `nvidia/nemotron-3.5-bolt-e4b` with one-click manager approval.
   - **AI Photo Check (advisory):** Task cards show an AI suggestion (pass / fail / unclear) on staff photo proof for thermostat readings, drinking water and closed blinds, via `nvidia/nemotron-3.5-super-vl-120b-a12b`. The manager makes the final call.

2. **Mobile companion app (`mobile/`):** an early React Native / Expo app for staff in the field that connects to the same Cloud Run API. See [mobile/README.md](mobile/README.md).

## Google Cloud + NVIDIA integration
Both must make a real feature work. Where each fits, how the demo shows it, and how to reproduce:

| Technology | Feature it powers | Status | Show in demo | Reproduce |
|---|---|---|---|---|
| **NVIDIA NIM (Text / Briefing)** | Writes the cited readiness brief from a validated evidence bundle; cannot set scores or approve anything (`nvidia/nemotron-3.5-bolt-e4b`) | **Verified live** (`nvidia/nemotron-3.5-bolt-e4b`, ~10.6s latency, valid JSON citations, `fallback: False`) | Console "Integrations" panel shows model id, last-brief source (AI vs template) and latency; brief header says `AI DRAFT` | `python scripts/smoke_nim.py`, then `make run` and Generate |
| **NVIDIA NIM (Vision / Photo proof)** | Advisory check of staff photo proof (`nvidia/nemotron-3.5-super-vl-120b-a12b`): suggests pass / fail / unclear for HT-01 (thermostat or AC at 78°F or below), HT-07 (drinking water available) and HT-09 (blinds closed). The manager still decides. | **Tested** on 13 labeled photos: 12/13 correct, 0 of 6 bad photos accepted, blurry photo marked unclear, ~22 s ([evidence](docs/05-ai-evaluation/model-comparison)). **Live** on Cloud Run. The previously configured `meta/llama-3.2-90b-vision-instruct` was retired by NVIDIA on 2026-11-16. | Task card shows "AI photo check (advisory)"; an outage shows "review by hand" | `NVIDIA_VISION_MODEL_ID` (default set) |
| **Google Cloud Run** | Hosts the API + console | **Verified deployed** (`climateops-api` in `climateops-justin`) | Integrations panel shows "running on Cloud Run: climateops-api"; public URL `https://climateops-api-4twvqq3jta-uc.a.run.app` | `deploy/README.md` |
| **Firestore** | Persists facilities, briefs, approvals, tasks, events | **Verified live** in Datastore/Firestore native mode | Integrations panel: Firestore "in use" | set `STORE_BACKEND=firestore` |
| **Cloud Storage (private)** | Staff proof uploads via short-lived signed URLs, tenant-scoped paths | **Verified live** (`climateops-justin-climateops-proof`) | Upload mode shows `gcs` | set `STORAGE_BUCKET` |
| **Secret Manager** | Holds `NVIDIA_API_KEY`, `INGEST_TOKEN` (never in Git) | **Verified live** mounted to Cloud Run | n/a | `deploy/README.md` step 1 |
| **Cloud Scheduler** | Calls `/internal/ingest` to refresh NWS data | **Verified live** (`climateops-ingest` in `us-central1`, every 5 min) | HTTP 200 on `/internal/ingest` | `deploy/README.md` step 3 |

If an AI service is unavailable, the console says so and shows the labelled template brief instead.

## Setup and run
Requires Python 3.12+.
```bash
make install      # venv + dependencies
make test         # 108 tests, no network or keys needed
make run          # http://localhost:8080  (API docs at /docs)
make demo         # in a second terminal: full approve-before-tasks walkthrough
```
Copy `.env.example` to `.env` (git-ignored) for real keys; see [TEAM-START.md](TEAM-START.md) and [developer notes](docs/07-implementation/dev-setup.md). With no NVIDIA key the app runs and uses an evidence-only template. Demo logins are fictional bearer tokens in `data/fixtures/demo_auth.json`.

**Sample inputs:** `data/fixtures/` (two DEMO orgs, one SIMULATED heat alert, task playbook with sources). **Dependencies:** `backend/requirements.txt`.

## Known limitations
- No verified user interviews; no impact figures are claimed.
- Demo weather is a labelled simulated alert (no live heat alerts occur in November). Live NWS mode is untested. The forecast chart uses sample values.
- Facility statuses are DEMO_SYNTHETIC. A public listing does not imply cooling-center status.
- Demo-token auth only; local runs use an in-memory store that resets on restart (the deployed app uses Firestore); the photo check is advisory and was tested on 13 labeled photos, not real facility photos; AI citation checks prove references exist, not that sentences are entailed (sampled human review still needed).
- Ranking weights are a first draft and need validation with facility managers.

## Submission links
- Deployed application: **https://climateops-api-4twvqq3jta-uc.a.run.app**
- OpenAPI / Swagger Docs: **https://climateops-api-4twvqq3jta-uc.a.run.app/docs**
- Recorded walkthrough (<=5 min): **[Watch on YouTube](https://youtu.be/_WyRHUPcL2w)** ([MP4 file](docs/09-submission/climateops_walkthrough.mp4))
- Presentation (<=8 slides): **[ClimateOps_Deck.pdf](docs/09-submission/ClimateOps_Deck.pdf)**
- Written summary (<=3 pages): **[ClimateOps_Summary.pdf](docs/09-submission/ClimateOps_Summary.pdf)** ([text version](docs/09-submission/summary.md))

## Team credits and individual contributions
| Contributor | GitHub | Role | Contribution |
|---|---|---|---|
| Blanca Perez | `@bcperez14` | **Team Lead** · AI Research | NVIDIA NIM smoke tests, model and prompt evaluation (Prompt B, brief accuracy from about 70% to 98–100%), AI photo-proof check (`nvidia/nemotron-3.5-super-vl-120b-a12b`), Google Cloud evidence screenshots, and team coordination |
| Justin Mafie | `@creova-gif` | **AI Cloud Lead** | Workflow definition, requirements, feature priorities, manager approval flow, value framing, UI/UX console engineering, and Cloud Run deployment |
| Kseniya Naumovich | `@ksen-nm` | **Cloud Data Analytics** | Facility and neighborhood records, Mott Haven / Melrose dataset validation, forecast quality, success metrics, and evaluation sets |
| Shiksha Kandel | `@Shiksha99` | **Cloud Cybersecurity** | Access security, sign-in and RBAC roles, API key management in Secret Manager, input validation, and facility data privacy |

## Project history
ClimateOps started as a mobile prototype built at the WiT × Mentor Me Collective × Newly Hackathon (Nov 6, 2026). It is kept for reference only and is **not part of this submission**: [climateops-newly-hackathon](https://github.com/bcperez14/climateops-newly-hackathon)

## Future Ideas (for Future Cohorts & Contributors)
- **Real-Time IoT HVAC Telemetry:** Connect MQTT/PubSub feeds from smart thermostats (e.g. Google Nest, BACnet building automation) to replace manual AC status reporting with live telemetry.
- **Automated NYC 311 Cooling Center Sync:** Automatically ingest daily open cooling center locations from NYC Open Data / 311 API to display public refuge options on the map.
- **Expand the AI photo check:** add more task types, test on real facility photos, and flag issues such as a water-filter warning light.
- **Offline Progressive Web App (PWA) for Staff:** Allow facility maintenance workers in basements or low-signal areas to record checklist tasks offline and sync evidence upon reconnecting.

## Sources

- NWS API docs: https://www.weather.gov/documentation/services-web-api
- NWS alerts API docs: https://www.weather.gov/documentation/services-web-alerts
- NYC Heat Vulnerability Index: https://a816-dohbesp.nyc.gov/IndicatorPublic/data-features/hvi/
- NYC cooling center info: https://portal.311.nyc.gov/article/?kanumber=KA-02663
- NVIDIA NIM/API Catalog: https://build.nvidia.com/
- Google Cloud Run: https://cloud.google.com/run/docs

This list is not itself evidence that a particular facility is vulnerable or open.

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

