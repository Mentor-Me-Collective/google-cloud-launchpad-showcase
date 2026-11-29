# Security: Photo Intake and Scans

**Owner:** Darrylynn
**Covers:** T3, T4, T5, T7, T8 from the test split

## What's here
| File | Purpose |
|------|---------|
| `photo_intake.py` | Security checks every uploaded photo must pass |
| `test_intake.py` | 12 automated tests proving the checks work |
| `injection_tests.md` | T4 prompt injection test plan (12 attacks) |
| `test_files/` | Good and bad files used by the tests |
| `evidence/` | Test logs, exiftool output, gitleaks scan |

## Functions in photo_intake.py
| Function | Threat | What it does |
|----------|--------|--------------|
| `validate_upload` | T8 | Rejects files over 5 MB, fake images, wrong types, and pixel bombs (over 50 MP) |
| `strip_metadata` | T5 | Rebuilds the photo from pixels only, removing GPS and all hidden data |
| `check_people` | T3 | Rejects photos with people; holds for human review if the AI fails (fail closed) |
| `photo_fingerprint` | T6 support | SHA-256 hash of the cleaned photo for the ITEM_LISTED event |

## How to run the tests
```bash
pip install pillow pytest
head -c 20M /dev/urandom > security/test_files/huge.jpg
cd security && pytest -v
```
`huge.jpg` is not saved in the repo (it's in `.gitignore`), so create it first.

## CI
`.github/workflows/gitleaks.yml` scans every push and pull request for leaked keys,
using read-only permissions (least privilege).

## Still to do
- T7: lock the photo bucket and move the NVIDIA key to Secret Manager (needs cloud access)
- S1: OWASP ZAP baseline scan (needs staging URL)
- Connect `check_people` to the NVIDIA vision model (with Xoliswa)

- ## Held photos (HOLD_FOR_REVIEW)
A photo is held when the person check could not run (for example, the NVIDIA service was down), so it may contain a person.

- **Where:** gs://resourcewise-514620-photos/held/<item_id>/<hash>.jpg. Private; never shown in the app; only the cleaned photo (no GPS or metadata) is stored.
- **Who reviews:** DD (security lead) during testing and the demo (Nov 23-28); after that, each school's approver once a review screen exists.
- **How often:** once a day during testing.
- **What to do:** if a held photo shows a person, delete it right away (`gcloud storage rm gs://resourcewise-514620-photos/held/<item_id>/<hash>.jpg`) and ask the lister to retake it. If it has no person, ask the lister to re-upload so it runs through the check again.
- **Automatic deletion:** a bucket lifecycle rule deletes everything in held/ after 7 days, so nothing is kept longer even if a review is missed.
- **The app cannot delete:** its account only has create and read access, so deletions are done by a person with Storage Admin.
## Known limitations and how we handled them

**Solved** = fixed and tested. **Reduced** = risk lowered, gap noted. **Open** = not done yet.

### Solved

| Risk | How we solved it | Proof |
|---|---|---|
| Fake, oversized or "pixel bomb" uploads | Allowlist (JPEG/PNG), 5 MB limit, 50 MP limit; uploads read only up to 5 MB + 1 byte | `evidence/rejected_photo_demo.*`, tests |
| Hidden GPS/metadata or data hidden inside images | Every photo is rebuilt from pixels only, so metadata and extra data are dropped | hidden-payload test |
| Faked logins | The service asks Supabase to verify the login token; fake or expired tokens get 401 (tested locally and on the live service) | `evidence/supabase_fake_token_check.txt`, `evidence/live_smoke_test.txt` |
| Photo on someone else's item, another school's item, or after approval | Endpoint checks school, lister and `submitted` status; the database UPDATE re-checks all three | photo_service tests |
| Path tricks through the item id (e.g. `../`) | Ids must be exactly `I` + 3-6 digits in both files; anything else is refused before the database or bucket | real-id tests |
| Review finding: real ids like `I005` were rejected (`int()`) | Replaced with the I-id rule, plus a test using the real `process_upload` | #33 |
| NVIDIA key misuse | App-only key in Secret Manager; personal key disabled | `evidence/gcp_setup_checks.txt` |
| Exposed info on the service | API docs pages off (live: 404); 6 security headers on every response (live: all present) | header test, `evidence/live_smoke_test.txt` |
| Photo service not deployed | Live on Cloud Run as `resourcewise-photos`, running as the limited `resourcewise-run` account with secrets from Secret Manager. Live smoke test: health ok, 6 headers, fake login 401, docs 404 | `evidence/live_smoke_test.txt` |
| Unscanned live service | OWASP ZAP baseline on the live photo service: 0 FAIL, 65 PASS, 3 low-risk WARN (2 are caused by our strict `no-store` cache rule) | `evidence/zap_photo_service_live.txt` |

### Reduced

| Risk | What we did | What's left |
|---|---|---|
| Photos showing people or students | NVIDIA person check rejects them; if the model fails, the photo is held, not accepted. Manual repo check found 3 old photos; I013 replaced and re-checked (NO PERSON). | AI can miss things, so an approver still reviews `held/` |
| Service connects as `postgres`; rw.internal token skips `items_guard` | Token in Secret Manager, readable only by `resourcewise-run`; applies inside one transaction only; every rule repeated in code and in the UPDATE | Future idea: narrow DB role (UPDATE `photo_ref`/`photo_hash`, SELECT items/profiles) |
| No audit event for photo uploads | Every decision is logged as JSON to Cloud Logging | `ITEM_PHOTO_ADDED` skipped; events table has no hash chain yet |
| Held photos | Private bucket, never shown publicly, auto-deleted after 7 days | Depends on an approver reviewing within 7 days |
| Public endpoint (`--allow-unauthenticated`) | Every upload needs a valid Supabase login; max 3 instances caps cost | No per-user rate limit |
| Temporary deploy permissions | The build account act-as grant was added only for the deploy and removed right after | Re-granted per redeploy |
| Cross-Origin-Resource-Policy header missing (ZAP 90004) | Low risk for a JSON API; responses are `no-store` and CORS stays closed until `ALLOWED_ORIGINS` is set | Add `Cross-Origin-Resource-Policy: same-site` at the `ALLOWED_ORIGINS` redeploy |
| ZAP cache warnings (10015, 10049) | We send `Cache-Control: no-store`, the strictest option; ZAP flags it for review only | Accepted as intended |

### Open

| Item | Waiting on |
|---|---|
| Full test suite on main (49 tests) | Tests-only PR |
| `ALLOWED_ORIGINS` for the hosted site | Currently allows only `http://localhost:3000` for testing; other sites blocked (`evidence/cors_check.txt`). Swap in the hosted address once known |
| No real end-to-end test | Signed in as a demo lister, listed a test item, uploaded a photo to the live service: every check ran (incl. NVIDIA person check), photo saved to Cloud Storage, photo_ref + photo_hash written through the lock, HTTP 200 | `evidence/live_e2e_decision_log.txt` |

### Future ideas
- Signed-URL endpoint so the app can display photos from the private bucket (short-lived links, no public bucket)
- Narrow database role for the photo service
- `ITEM_PHOTO_ADDED` events with a hash chain
- Per-user upload rate limit
