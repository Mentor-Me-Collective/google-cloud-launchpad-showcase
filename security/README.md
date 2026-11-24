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
