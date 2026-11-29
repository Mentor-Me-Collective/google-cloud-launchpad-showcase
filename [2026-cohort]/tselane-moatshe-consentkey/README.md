# ConsentKey

**A parent changes a consent once, and the school can prove every system followed.**

ConsentKey is a prototype that lets a parent grant or withdraw consent for their child (Photos, School Trips, Medical, Contact Details). It sends the change to every school system that holds that consent, shows the parent whether each one followed, and records every step in a tamper-evident audit trail.

Built by Team ConsentKey for the Mentor Me Collective Google Cloud Launchpad (BUILD capstone, 2026). Supports **SDG 16: Peace, Justice and Strong Institutions** (accountable, transparent institutions).

> **Prototype.** All data is fictional. Parent verification and staff login are simulated. This project makes no claim of legal compliance.

## Why it matters

Schools often hold consent in several places: photo libraries, trip registers, learner records. When a parent withdraws consent, nobody can easily show that every system followed. Under South Africa's POPIA, children's personal information and health information are protected, and consent can be withdrawn. ConsentKey makes "did the school follow my choice?" something a parent can see, and the school can prove.

*(Legal points are drawn from secondary sources and are still being checked against the Act. See `docs/problem-evidence.md`.)*

## Team

| Name | Role |
|------|------|
| Tselane Moatshe | Team Lead, Legal and Privacy |
| Manoj Kasula | Integration and dashboard |
| Esther Olatunji | Data model |
| Thando Radinne | Security and audit |

## What it does

- Parent dashboard with the four consent types and live status
- **Approval rules:** Photos apply at once. School Trips and Contact Details need the Admin Officer (S-01). Medical needs the Information Officer (S-02). The wrong role is blocked.
- Fans each change out to three simulated school systems, with a step-by-step completion history and an impact count ("2 of 2 systems updated")
- Append-only, SHA-256 hash-chained audit trail that detects edits
- State, pending approvals and audit entries persist in Firestore and survive a restart
- AI draft feature: a parent's message becomes a draft request, and the parent must confirm it with their PIN before anything changes. Built with a manual fallback; not yet live-tested with a real NVIDIA key.

## Google Cloud services used

| Service | How it is used |
|---------|----------------|
| **Firestore** | Stores consent state, pending approvals and the audit trail. Runs on Google's local emulator in this project. Real Firestore is supported through environment settings, with no code change. |
| **Cloud Run** | The app runs in a Cloud Run-compatible container. **It is not deployed to Cloud Run in this submission.** |

### What each part maps to in Google Cloud

| What ConsentKey uses | Google Cloud equivalent | Status in this project |
|----------------------|------------------------|------------------------|
| Firestore (local emulator) | Firestore, Native mode | Emulator in use. Real Firestore possible through environment settings. |
| App in a Docker container | Cloud Run | Container is Cloud Run-compatible. Not deployed. |
| API keys and settings in environment variables | Secret Manager | Environment variables only. Never committed. |
| Audit trail stored in Firestore | Firestore with security rules | Rules to be written. |
| NVIDIA NIM message drafting | NVIDIA API catalog (nearest Google equivalent: Vertex AI) | Built; live test not yet run |

## NVIDIA technology

NVIDIA NIM (Nemotron model, nvidia/nemotron-3.5-lightning-30b-a3b) turns a parent's free-text message into a draft consent request. The model only drafts. It never approves or applies a change, and the parent confirms with their PIN before anything is submitted. The API key is read on the server from an environment variable and is never committed. If the AI helper fails or has no key, the app shows "The AI helper is unavailable, please use the manual form" and the manual switches still work. The live endpoint has not yet been tested with a real key, so the feature is built with a manual fallback and not yet live-tested.

## Demo video

Watch the demo video (3 min 13 s): [ConsentKey demo on Google Drive](https://drive.google.com/file/d/18-DJuIlJh49p5aSHk0vIJuyTPfCfs9TJ/view?usp=drive_link)

Presentation deck (8 slides): [docs/ConsentKey-Demo-Presentation.pdf](docs/ConsentKey-Demo-Presentation.pdf)

## Setup and run

Requirements: Docker Engine 24+ with Compose v2, or Node.js 22 and npm 10+.

```bash
docker compose up --build
# open http://localhost:3000
```

Without Docker (in-memory, no Firestore):

```bash
npm install
npm run dev
```

Run the tests with `npm test` (165 tests reported passing on this copy; the Firestore rules tests need the emulator and were not run). Screenshots of an earlier test run (138 tests on the integration build) and an explanation are in [docs/test-evidence](docs/test-evidence/README.md).

**How to try it:** sign in with a fictional parent. Before starting, set your own demo PIN (4 to 8 digits) in `CONSENTKEY_DEMO_PIN` and your own admin PIN in `CONSENTKEY_ADMIN_PIN`. No PINs are published in this repository. The demo usernames are `amara`, `ben`, `chen`, `dumi` (not verified), `naledi` (S-01), `johan` (S-02) and `admin` and toggle a consent. School Trips and Medical show "awaiting sign-off". Sign in as the matching staff officer, open Requests, and approve or decline. Open the Audit trail to see the record and the "chain intact" check.

**Secrets:** API keys are set in a local `.env` file or server environment, never in the code. `.env` is git-ignored.

## Privacy and legal approach

- **The parent decides.** A parent can grant or withdraw consent at any time and sees whether every system followed.
- **A person checks sensitive changes.** Medical, School Trips and Contact Details changes need approval by a named staff member before any system changes.
- **Every change is traceable.** The audit trail records who did what and when, and how they were verified. It shows when an entry has been edited.
- **Collect the minimum.** The data model stores IDs and consent states, not medical details or ID numbers.
- **AI assists but does not decide.** The parent confirms every AI-drafted request with their PIN.
- **Fictional data only.** Responsibility for real data would stay with the school, even when a cloud provider processes it.

## Known limitations

- Sign-in is a username and PIN for fictional demo users. It is prototype sign-in, not production authentication
- The three school systems are simulations
- No Firestore security rules yet
- Audit entries are saved to Firestore best-effort, so a crash could drop one. This is a tamper-evident prototype, not a production guarantee.
- Retention and deletion rules are not implemented
- Cloud Run deployment is not done
- Not tested with real parents or schools beyond 7 feedback responses

## Future ideas (for the next cohort)

- Real authentication and a hashed, rate-limited PIN
- Firestore security rules that make audit entries impossible to edit
- Deploy to Cloud Run with proper secrets and IAM
- Real school-system connectors instead of simulations
- Retention and deletion rules for the audit trail, set with legal advice
- An approval time limit with escalation, never auto-approved
- Emergency-contact approval shown in the interface
- A parent notification when a change completes or is declined

## Documentation

The `docs/` folder holds the scenarios, MVP guide, accountability notes, data model, legal decisions log, problem evidence and user feedback plan.

## Licence

This project is released under the **MIT Licence**. See the [`LICENSE`](LICENSE) file for the full text.

Copyright (c) 2026 Team ConsentKey: Tselane Moatshe, Manoj Kasula, Esther Olatunji, Thando Radinne.

The code is a student prototype that uses fictional data. It is provided "as is", without warranty of any kind.
