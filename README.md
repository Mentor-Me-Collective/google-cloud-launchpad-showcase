# ResourceWise

A supply exchange for a group of schools. Schools list surplus supplies, post what they're short of, and pass items along, with both schools signing off on every handoff.

Built for the MMC BUILD capstone. UN Sustainable Development Goal 4: Quality Education.

> **Status (Nov 7, 2026):** working prototype. Everything in this repo uses fictional schools, people and supplies. No real student data, staff data or photos of people.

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

1. **List.** A school adds an item with a photo, category, quantity and condition. New items start as *submitted*.
2. **Confirm.** A second person at the same school checks it. Confirmation is blocked if the photo is missing, the quantity is below 1, or the category isn't one of the three allowed. Possible duplicates are flagged.
3. **Match.** A school posts a need. ResourceWise suggests the best confirmed item from a *different* school in the same category, with enough quantity and at least the minimum condition. If nothing fits, it says "No match" and explains why. It never forces a match.
4. **Claim and hand off.** The receiving school claims what it needs (up to the amount available). Both schools verify the handoff, the item is marked *transferred*, and the available quantity goes down.
5. **Track.** A dashboard shows inventory accuracy, confirmed vs submitted items, matched vs unmatched needs, surplus vs need by category, and a data quality panel.

**Categories:** `paper_writing`, `books_learning`, `stem_tech`
**Conditions (lowest to highest):** `needs_repair`, `usable`, `good`, `new`
**Out of scope:** chemicals, food, furniture, and any device that could hold student data.

## Security

Security was designed in from the start. Each control has a test or evidence file.

| Control | What it does | Evidence |
| --- | --- | --- |
| Photo intake checks | Rejects files over 5 MB, files that aren't really images, and anything other than JPEG or PNG. Blocks "pixel bombs" over 50 megapixels | `security/` tests (T8) |
| Location and metadata stripping | Every photo is rebuilt from its pixels, which removes GPS and other hidden data | Before and after exiftool output (T5) |
| Person detection | Photos with a person in them are rejected. If the AI check fails, the photo is held for review instead of let through | `security/` tests (T3) |
| Photo fingerprint | SHA-256 of each cleaned photo is stored with the listing, so a swapped photo is detectable | `security/` |
| Two-party handoff | Only the giving school can issue a 6-digit code, and only the receiving school can enter it. The code is stored hashed, works once, expires in 24 hours, and locks after 5 wrong tries | `security/tests/test_authorization.py` |
| Tamper-evident audit log | Every step is an event in an insert-only table. Each event's hash includes the previous event's hash, so editing any past event breaks the chain | `security/verify_transfer.py`, `security/evidence/` (T6) |
| Prompt injection defenses | API keys are never in a prompt. Listing text is shown as plain text, never HTML. The server enforces claims and handoffs even if the AI is fooled | T4 test plan, `data-quality/` injection cases |
| Secret scanning | gitleaks runs on every push and pull request | `.github/workflows/` |
| Web scan | OWASP ZAP baseline scan: 0 fails, 9 warnings, 59 passes | `security/` ZAP report |

TODO: real sign-in with a lister and an approver per school is in progress. Until it lands, the hosted prototype lets a viewer pick which school they are.

## Data and accuracy testing

All test data lives in [`data-quality/`](data-quality/README.md):

- 10 fictional schools, 60 supply listings (20 per category), 50 needs (30 core plus 20 extra no-match)
- Answer keys for item categories and expected matches
- 18 items marked `eval_only`, held out from prompts, tuning and the demo, used only for scoring
- Planted duplicates, wrong labels, no-match needs, security edge cases and injection strings (XI02 to XI11)

**Targets:** category accuracy 90%+, top-1 match 80%+, top-3 match 95%+, false matches on no-match needs under 5%. Reported per category.

TODO: add the latest accuracy_eval results.

## Google Cloud and NVIDIA

TODO: fill in once the integrations are built and demoed. For each one: which service or model, what feature it powers, and how to reproduce it.

| Technology | Feature it powers | How to reproduce |
| --- | --- | --- |
| Google Cloud: TODO | TODO | TODO |
| NVIDIA: TODO | TODO | TODO |

## Run it yourself

TODO: final setup steps for the chosen build. Current backend prototype (FastAPI + PostgreSQL):

```bash
git clone https://github.com/cyberedot/resourcewise.git
cd resourcewise
python3 -m venv .venv
source .venv/bin/activate
pip install fastapi uvicorn "psycopg[binary]" python-dotenv pydantic
# create the database and tables, then add a .env with DATABASE_URL and DEMO_PASSWORD
python seed.py
uvicorn main:app --reload
```

Then open `http://127.0.0.1:8000/docs`.

Run the security tests and verify the audit chain:

```bash
pip install pytest requests
pytest -v security/tests/
python security/verify_transfer.py security/evidence/events.json
```

Never commit `.env` or API keys. `.gitignore` already excludes them.

## Demo

- Hosted prototype: TODO (link)
- Demo video (5 minutes max): TODO (link)
- Slides (8 max): TODO (link)
- Summary (3 pages max): TODO (link)

## Team and contributions

| Person | Role | Contributions |
| --- | --- | --- |
| E.L. Lucas | Team lead, authorization tests, audit proof, UX | Product brief, threat model and team plan, authorization and handoff tests, audit chain verification, PR reviews, README |
| Darrylynn Dean | Security: intake, cloud config, AI safety | Photo intake checks, metadata stripping, person detection logic, photo fingerprinting, T4 prompt injection plan, gitleaks workflow, OWASP ZAP scan |
| Ramya Kota | Data validation, seed data, agent test plan | All seed data and answer keys, eval_only holdout, edge cases and injection strings, validator and accuracy scoring scripts, data quality test plan |
| Xoliswa  Sibanyoni| Builder | FastAPI backend: listing, confirmation, matching, claims, handoff codes with lockout, hash-chained audit log |

## Credits

- Built during MMC BUILD, Fall 2026, including the Newly hackathon on Nov 6, 2026.
- AI assistance was used to draft some scripts, tests and documents. All of it was reviewed and adapted by the team.
- All schools, people, supplies and data are fictional.
