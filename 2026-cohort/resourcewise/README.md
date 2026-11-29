# ResourceWise

A supply exchange for a group of schools. Schools list surplus supplies, post what they're short of, and pass items along, with both schools signing off on every handoff.

Built for the MMC BUILD capstone. UN Sustainable Development Goal 4: Quality Education.

> **Status (Nov 24, 2026):** final week of BUILD. Everything in this repo uses fictional schools, people and supplies. No real student data, staff data or photos of people.

---

## Audience

Teachers and supply coordinators at a small group of schools (10 fictional schools in this prototype) who already share informally and want a safer, faster way to do it.

## Problem

Some schools end the term with boxes of paper, books or lab supplies they won't use, while a school nearby is short of the same things. Today that sharing, when it happens at all, runs on email and goodwill.

The cost of missing supplies lands on teachers:

- 95% of US public school teachers reported spending their own money on classroom supplies, without reimbursement (National Teacher and Principal Survey, reported by [Chalkbeat, Oct 1, 2024](https://www.chalkbeat.org/2024/10/01/teachers-buying-classroom-supplies-with-their-own-money)).
- Teachers spent an average of $895 out of pocket in the 2024-25 school year, up 49% from $600 in 2015 (AdoptAClassroom.org survey, reported by [Education Week, Aug 25, 2026](https://www.edweek.org/leadership/see-the-school-supplies-teachers-buy-for-students/2026/08)).

These are working assumptions, not yet tested with teachers:

- **Assumption 1:** surplus goes to waste or into storage because there's no easy way to tell other schools it exists.
- **Assumption 2:** schools hold back from sharing because there's no record of who gave what to whom.
- **Assumption 3:** a handoff both schools confirm, with a record that can't be quietly edited, would make schools more willing to share.

We have not yet interviewed teachers. Testing these assumptions is our first next step.

## Solution

ResourceWise covers the whole path from a box in a cupboard to a confirmed handoff:

1. **Sign in.** Each school has two accounts: a lister and an approver. A signed-in user can only act for their own school.
2. **List.** The lister adds an item with a photo, category, quantity and condition. Photos are checked for file safety, stripped of location data, and checked for people before they're saved. NVIDIA suggests the category. New items start as *submitted*.
3. **Confirm.** The school's approver checks the item. Approvers can never confirm an item they listed. Confirmation is blocked if the photo is missing, the quantity is below 1, or the category isn't allowed. Possible duplicates are flagged.
4. **Match.** A school posts a need. ResourceWise suggests the best confirmed item from a *different* school in the same category, with enough quantity and at least the minimum condition. If nothing fits, it says "No match" and explains why. It never forces a match.
5. **Claim and hand off.** The receiving school claims what it needs, up to the amount available. Each school's approver verifies its own side of the handoff. Stock only moves once both sides have verified.
6. **Record.** Every step is written to an events log by the database itself. Nobody can edit or delete an event, not even with the admin key.

**Categories:** `paper_writing`, `books_learning`, `stem_tech`
**Conditions (lowest to highest):** `needs_repair`, `usable`, `good`, `new`
**Out of scope:** chemicals, food, furniture, and any device that could hold student data.

## How it's built

The app talks to Supabase directly for sign-in, listings, needs, claims and handoffs, so the sharing rules are enforced by the database itself. A small Python service on Google Cloud Run handles photo uploads only: it runs the photo checks, stores the cleaned photo in Cloud Storage and saves `photo_ref` and `photo_hash` on the item. The FastAPI prototype backend (`main.py`) is where we first built matching, handoff codes and the hash-chained audit log; it stays in the repo for reference and is not the deployed backend.

| Part | Technology | Status |
| :--- | :--- | :--- |
| App screens (sign-in, listings, needs, claims, handoffs) | Web/mobile app on Supabase | In progress |
| Data, sign-in, school rules, events log | Supabase (Postgres, Auth, row-level security, triggers) | Done |
| Photo upload service | Python on Google Cloud Run, photos in Cloud Storage | Live: [health check](https://resourcewise-photos-1067924370810.us-central1.run.app/health) |
| Category suggestion | NVIDIA model via build.nvidia.com | Built and scored |
| API keys and database connection | Google Secret Manager | Done |
| Automated checks | GitHub Actions on every pull request, including gitleaks secret scanning | Done |
| Prototype backend | FastAPI (`main.py`) | Reference only |

## Google Cloud and NVIDIA

**GCP services used:** Cloud Run, Cloud Storage, Secret Manager, Cloud Build, IAM (least-privilege service account). **AI:** NVIDIA Nemotron via build.nvidia.com. Architecture diagram: [`docs/architecture.png`](docs/architecture.png).

| Technology | Feature it powers | How to reproduce |
| :--- | :--- | :--- |
| **NVIDIA** `nemotron-3-nano-omni-30b-a3b-reasoning` (build.nvidia.com) | **Category suggestion:** suggests paper_writing, books_learning or stem_tech from an item's photo and description. 94.4% on held-out items vs 44.4% for a keyword baseline | `data-quality/src/data_quality/` category script with your own key in `NVIDIA_API_KEY`; score with `accuracy_eval --subset eval` |
| **NVIDIA** (same model) | **Person detection:** rejects photos with people. Photos are shrunk to 1024px and stripped of location data before sending. Any unclear answer, error or timeout holds the photo for review | `security/nvidia_person.py`; tests in `security/test_nvidia_person.py` run without a real key |
| **Google Cloud Run** | Hosts the photo upload service (`POST /items/{item_id}/photo`) | See "Deploy the photo service" below |
| **Google Cloud Storage** | Stores cleaned photos; held photos go to a private `held/` folder that is auto-deleted after 7 days | Bucket `resourcewise-514620-photos` |
| **Google Secret Manager** | Stores `nvidia-api-key` and `database-url`; only the app's own service account (`resourcewise-run`) can read them | Secrets are added by the project owner in the console, never in code or chat |

## Security

Security was designed in from the start. Each control has a test or evidence file.

| Control | What it does | Evidence |
| :--- | :--- | :--- |
| Own school only | A user can only create or change records for their own school | `security/evidence/` Supabase checks (PR #21) |
| Two-person confirm | Only an approver can confirm an item, never one they listed | PR #21 |
| No self-claims | A school can't claim its own listing | PR #21 |
| No over-claims | A claim can't exceed the available quantity, even if two arrive at once | PR #21 |
| Two-party handoff | Each side of a handoff is verified only by that school's approver | PR #21 |
| Locked events log | Events can't be edited, deleted or wiped, even with the service key. App users can't write events directly | PR #21 |
| Locked functions | App users can call only six app functions; every internal helper is revoked | PR #21 |
| Tamper-evident audit chain | Each event's hash includes the previous one, so editing any past event breaks the chain. Verified on a real transfer; a one-field edit was caught | `security/evidence/verify-ok.txt`, `verify-tampered.txt` |
| Photo intake checks | Rejects files over 5 MB, files that aren't really images, non-JPEG/PNG, and "pixel bombs" over 50 megapixels | `security/` tests |
| Location stripping | Every photo is rebuilt from its pixels, removing GPS and other hidden data | Before and after exiftool output |
| Person detection | Photos with people are rejected; if the AI is unsure or down, the photo is held for review, never let through | `security/evidence/nvidia_person_test_log.txt` (12 passing) |
| Prompt injection defenses | API keys are never in a prompt. Listing text is treated as data and shown as plain text, never HTML. The database enforces claims and handoffs even if the AI is fooled | T4 test plan; injection cases XI02 to XI11 |
| Least-privilege cloud access | The app runs as its own service account. The deployer has no Owner or admin roles | `DECISIONS.md` (Nov 18) |
| Secret scanning | gitleaks runs on every push and pull request | `.github/workflows/` |
| Web scan | OWASP ZAP baseline: 0 fails, 9 warnings, 59 passes. Rerun after deploy | `security/` ZAP report |
| Account security | MFA required for every team member's Supabase account | `DECISIONS.md` (Nov 14) |

Still to do: XSS checks (XI10, XI11) and a ZAP rerun against the live service, once the app screens are live.

## Data and accuracy testing

All test data lives in [`data-quality/`](data-quality/README.md):

- 10 fictional schools, 60 supply listings (20 per category), 50 needs (30 core plus 20 extra no-match)
- Answer keys for item categories and expected matches
- 18 items marked `eval_only`: held out from prompts, tuning and the demo, used only for scoring
- Planted duplicates, wrong labels, no-match needs, security edge cases and injection strings (XI02 to XI11)
- 20 demo sign-ins: one lister and one approver per school, all fictional `example.org` emails

| Measure | Target | Result |
| :--- | :--- | :--- |
| Category accuracy (held-out 18 items) | 90%+ | **94.4%** (keyword baseline 44.4%) |
| Matching: top-1, top-3 | 80%+, 95%+ | Keyword baseline: 100%, 100%. App's rule-based matcher: scoring next |
| False matches on no-match needs (25 of the 50 needs) | under 5% | Keyword baseline: 20% (5 of 25). App's rule-based matcher: scoring next |

Known weak spot: math manipulatives (pattern blocks, base-ten blocks, fraction tiles) get labeled stem_tech instead of books_learning.

## Run it yourself

**1. Database (Supabase)**

1. Create a Supabase project.
2. In the SQL editor, run in order: `supabase/resourcewise_supabase.sql`, then `supabase/seed_data.sql`.
3. Create the 20 demo sign-ins from `data-quality/data/seed/users.csv` (Authentication → Users), then run `supabase/link_profiles.sql`.

**2. App**

Still to do once the app screens are merged: the app will read the Supabase **Project URL** and **anon** key from environment settings (names in `docs/newly-handoff.md`). Never put the `service_role` key in the app.

**3. Deploy the photo service (Google Cloud Run)**

Live at `https://resourcewise-photos-1067924370810.us-central1.run.app` (`/health` returns `{"status":"ok"}`; uploads without a valid Supabase login return 401).

From a fresh copy of `main` (Cloud Shell works well):

```bash
gcloud run deploy resourcewise-photos --source . \
  --project resourcewise-514620 --region us-central1 \
  --service-account resourcewise-run@resourcewise-514620.iam.gserviceaccount.com \
  --set-secrets NVIDIA_API_KEY=nvidia-api-key:latest,DATABASE_URL=database-url:latest,RW_INTERNAL_TOKEN=rw-internal-token:latest \
  --set-env-vars NVIDIA_VISION_MODEL=nvidia/nemotron-3-nano-omni-30b-a3b-reasoning,NVIDIA_ENABLE_THINKING=false,NVIDIA_MAX_TOKENS=512,PHOTO_BUCKET=resourcewise-514620-photos,SUPABASE_URL=<your Supabase project URL>,SUPABASE_ANON_KEY=<your Supabase publishable key> \
  --set-build-env-vars GOOGLE_ENTRYPOINT="uvicorn photo_service:app --host 0.0.0.0 --port 8080" \
  --max-instances=3 --allow-unauthenticated
```

- `--set-secrets` attaches each Secret Manager secret to the setting the code reads, by name only; values never appear in the command or the repo.
- `GOOGLE_ENTRYPOINT` makes Cloud Run start `photo_service.py`, not the prototype `main.py`.
- `--allow-unauthenticated` lets the app reach the service from any browser; the code itself rejects any upload without a valid Supabase login.
- `requirements.txt` lists the Python packages and `.gcloudignore` keeps tests, docs and evidence out of the build.

**Least privilege during deploys:** the build account has only Google's `roles/run.builder` role. The developer's permission to start builds as that account is granted for the length of a deploy and removed afterwards.

**4. Security tests**

```bash
pip install -r requirements.txt
pytest -v security/
python security/verify_transfer.py security/evidence/events.json
```

Never commit `.env` or API keys. `.gitignore` already excludes them.

## Demo

- Demo video (3:43): [ResourceWise demo on YouTube](https://youtu.be/LkonXdXMgbc)
- App walkthrough video (1:55): [ResourceWise app walkthrough on YouTube](https://youtu.be/Z1OZafpB8vw)
- Clickable app prototype: [ResourceWise Prototype](https://claude.ai/artifact/NusWdy9EEu9UFJWSCXtHTU) (fictional data; follows the same rules as the Supabase database and photo service)
- Slides (8 slides): [ResourceWise Capstone Deck](https://claude.ai/artifact/424CEk4xfUNSSfwewB9ToE)
- Written summary (3 pages max): [ResourceWise Written Summary](https://docs.google.com/document/d/1B2yTlt6jEWg-k76ZKqEhV5seQLf4UHcpmFPDjYwZnSU/edit?usp=sharing)
- Security evidence: [`security/evidence/`](security/evidence/) holds the test logs, the audit chain verification (`verify-ok.txt`, `verify-tampered.txt`) and the Supabase rule checks

## Known limitations

- The photo service connects with a full-access database login. A limited account that can add events but never change them is planned after BUILD.
- The hash-chained audit log runs in the prototype backend; the live Supabase events log is add-only but not yet hash-chained.
- Photo uploads are not yet written to the events log (no ITEM_PHOTO_ADDED event). The event type is allowed; adding it is one insert in the upload's transaction.
- Category accuracy was scored on 18 held-out items; a larger and photo-based test is next.
- Matching is rule-based, not AI. The keyword baseline is scored; scoring the app's own matcher on the same 50 needs is next.
- Problem assumptions have not yet been tested with teachers.

## Future ideas

Breadcrumbs for the next cohort, if you want to build on ResourceWise:

- **Talk to teachers first.** Our problem statement rests on three assumptions we never tested. A handful of interviews would tell you whether surplus and trust are the real blockers.
- **Score categories from photos.** Our 94.4% came from 18 held-out items. A bigger test set, and one that uses the photo, would show whether it holds up.
- **Fix math manipulatives.** Pattern blocks, base-ten blocks and fraction tiles get sorted as STEM & Tech instead of Books & Learning. That is our one known weak spot.
- **Bring the hash chain into Supabase.** The tamper-evident audit chain works in the prototype backend (`main.py`). Moving it into the live events table would make every handoff provable.
- **Give the photo service a limited database account** that can add events but never change or delete them.
- **Pilot with real schools** and track units shared, needs matched, and days from listing to handoff.

## Team and contributions

| Person | Role | Contributions |
| :--- | :--- | :--- |
| E.L. Lucas | Team lead, Cloud Cybersecurity | Product brief, threat model and team plan, audit chain verification and tamper test, PR reviews, least-privilege cloud setup, Team Hub, README, deck and video |
| Darrylynn Dean | Cloud Cybersecurity | Photo intake checks, location stripping, NVIDIA person detection with thinking-model handling, photo fingerprinting, held-photo policy and 7-day auto-delete, rejected-photo evidence, T4 prompt injection plan, gitleaks, OWASP ZAP, deploy files and Google Cloud deployment |
| Ramya Kota | Cloud Data Analytics | Seed data and answer keys, eval_only holdout and scoring scripts, 49 cleaned and licensed photos, 50-need matching test set, edge cases and injection strings, Supabase schema, rules and hardening, live database checks, photo column lock, NVIDIA category suggestion |
| Xoliswa Sibanyoni | Cloud Engineer | Prototype backend (listing, matching, claims, handoff codes with lockout, hash-chained audit log), app screens |

## Credits

- Built during MMC BUILD, Fall 2026, including the Newly hackathon on Nov 6, 2026.
- AI assistance was used to draft some scripts, tests and documents. All of it was reviewed and adapted by the team.
- All schools, people, supplies and data are fictional.
