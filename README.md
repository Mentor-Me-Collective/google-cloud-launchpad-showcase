# ResourceWise

A supply exchange for a group of schools. Schools list surplus supplies, post what they're short of, and pass items along, with both schools signing off on every handoff.

Built for the MMC BUILD capstone. UN Sustainable Development Goal 4: Quality Education.

> **Status (Nov 18, 2026):** in active development. Everything in this repo uses fictional schools, people and supplies. No real student data, staff data or photos of people.

---

## Audience

Teachers and supply coordinators at a small group of schools (10 fictional schools in this prototype) who already share informally and want a safer, faster way to do it.

## Problem

Some schools end the term with boxes of paper, books or lab supplies they won't use, while a school nearby is short of the same things. Today that sharing, when it happens at all, runs on email and goodwill.

These are working assumptions, not yet tested with teachers:

- **Assumption 1:** surplus goes to waste or into storage because there's no easy way to tell other schools it exists.
- **Assumption 2:** schools hold back from sharing because there's no record of who gave what to whom.
- **Assumption 3:** a handoff both schools confirm, with a record that can't be quietly edited, would make schools more willing to share.

TODO: replace with findings once we talk to teachers.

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

| Part | Technology | Status |
| :--- | :--- | :--- |
| App screens (sign-in, listings, needs, claims, handoffs) | Web/mobile app built from `docs/newly-handoff.md` | In progress |
| Data, sign-in, school rules, events log | Supabase (Postgres, Auth, row-level security, triggers) | Done |
| Photo checks and person detection | Python service on Google Cloud Run | Built and tested; deploying |
| Category suggestion | NVIDIA model via build.nvidia.com | Built and scored |
| API keys | Google Secret Manager | Setting up |
| Secret scanning | gitleaks on every push and pull request | Done |

## Google Cloud and NVIDIA

| Technology | Feature it powers | How to reproduce |
| :--- | :--- | :--- |
| **NVIDIA** `nemotron-3-nano-omni-30b-a3b-reasoning` (build.nvidia.com) | **Category suggestion:** suggests paper_writing, books_learning or stem_tech from an item's photo and description. 94.4% on held-out items vs 44.4% for a keyword baseline | `data-quality/src/data_quality/` category script with your own key in `NVIDIA_API_KEY`; score with `accuracy_eval --subset eval` |
| **NVIDIA** (same model) | **Person detection:** rejects photos with people. Photos are shrunk to 1024px and stripped of location data before sending. Any unclear answer, error or timeout holds the photo for review | `security/nvidia_person.py`; tests in `security/test_nvidia_person.py` run without a real key |
| **Google Cloud Run** | Hosts the photo-check service | TODO: deploy steps once live |
| **Google Secret Manager** | Stores the NVIDIA key; only the app's own service account can read it | TODO: setup steps once live |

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

TODO: XSS checks (XI10, XI11) and the post-deploy ZAP rerun, once the app screens are live.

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
| Matching: top-1, top-3 | 80%+, 95%+ | TODO |
| False matches on no-match needs | under 5% | TODO |

Known weak spot: math manipulatives (pattern blocks, base-ten blocks, fraction tiles) get labeled stem_tech instead of books_learning.

## Run it yourself

**1. Database (Supabase)**

1. Create a Supabase project.
2. In the SQL editor, run in order: `supabase/resourcewise_supabase.sql`, then `supabase/seed_data.sql`.
3. Create the 20 demo sign-ins from `data-quality/data/seed/users.csv` (Authentication → Users), then run `supabase/link_profiles.sql`.

**2. App**

TODO: final steps once the app screens are merged. The app reads the Supabase **Project URL** and **anon** key from environment settings (names in `docs/newly-handoff.md`). Never put the `service_role` key in the app.

**3. Security tests**

```bash
pip install -r requirements.txt
pytest -v security/
python security/verify_transfer.py security/evidence/events.json
```

Never commit `.env` or API keys. `.gitignore` already excludes them.

## Demo

- Demo video (5 minutes max): TODO (link)
- Slides (8 max): TODO (link)
- Summary (3 pages max): TODO (link)

## Team and contributions

| Person | Role | Contributions |
| :--- | :--- | :--- |
| E.L. Lucas | Team lead, authorization tests, audit proof, UX | Product brief, threat model and team plan, audit chain verification and tamper test, PR reviews, least-privilege cloud setup, Team Hub, README, deck and video |
| Darrylynn Dean | Security: intake, cloud config, AI safety | Photo intake checks, location stripping, NVIDIA person detection with thinking-model handling, photo fingerprinting, T4 prompt injection plan, gitleaks, OWASP ZAP, Google Cloud deployment |
| Ramya Kota | Data quality and database | Seed data and answer keys, eval_only holdout and scoring scripts, edge cases and injection strings, Supabase schema, rules and hardening, NVIDIA category suggestion, photos |
| Xoliswa Sibanyoni | Builder | Prototype backend (listing, matching, claims, handoff codes with lockout, hash-chained audit log), app screens |

## Credits

- Built during MMC BUILD, Fall 2026, including the Newly hackathon on Nov 6, 2026.
- AI assistance was used to draft some scripts, tests and documents. All of it was reviewed and adapted by the team.
- All schools, people, supplies and data are fictional.
