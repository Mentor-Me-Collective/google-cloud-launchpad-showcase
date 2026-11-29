# data-quality/ — Ramya

Test data and answer keys so the team can measure whether the AI categorizes and matches school supplies correctly, and whether bad data gets caught.

**Everything here is fictional.** No real schools, students, or staff. No photos with people, name tags, student work, or school logos.

This folder lives inside the team repo. The team's root `README.md` and `Decisions.md` are separate and untouched.

## What's in this folder

```
data-quality/
├── README.md                          this file
├── docs/data-quality-test-plan.md     accuracy test plan and edge cases
├── data/
│   ├── seed/                          schools, items, needs, answer keys (CSV)
│   ├── edge_cases/                    planted duplicates, wrong labels, no-match needs (CSV)
│   ├── photos/                        supply photos, named I001.jpg etc.
│   └── resourcewise_seed_data.xlsx    everything above in one workbook
├── src/data_quality/                  Python scripts (optional)
├── tests/                             automated checks (optional)
├── pytest.ini
└── requirements.txt
```

| File | What it is | Who uses it |
|---|---|---|
| `docs/data-quality-test-plan.md` | Metrics, targets, edge cases, results log | Whole team |
| `data/seed/schools.csv` | 10 fictional schools (S09 mostly needs, S10 mostly surplus) | Xoliswa, E.L. |
| `data/seed/items.csv` | 60 supply listings, 20 per category. `eval_only = true` on 18 held-out items | Xoliswa (load into app), scoring |
| `data/seed/needs.csv` | 30 needs from other schools | Xoliswa (load into app) |
| `data/seed/needs_extra.csv` | 20 more needs that should match nothing (some are near-misses) | Accuracy tests |
| `data/seed/answer_key_needs_extra.csv` | Answer key for those 20 (all `none`) | Accuracy tests |
| `data/seed/answer_key_items.csv` | The correct category for every item | Accuracy tests |
| `data/seed/answer_key_needs.csv` | Expected match for every need | Accuracy tests |
| `data/edge_cases/duplicates.csv` | 5 planted duplicate listings | E.L., Darrylynn |
| `data/edge_cases/wrong_labels.csv` | 5 planted mislabeled listings | E.L., Darrylynn |
| `data/edge_cases/no_match_needs.csv` | 4 needs with no match, out of scope, or too vague | E.L., Darrylynn |
| `data/seed/users.csv` | 21 fictional users (`user_id, name, email, school_id, role`): a lister and approver per school plus one admin | Security tests |
| `data/edge_cases/security_cases.csv` | 12 security cases: own-listing claim, over-claim (vs the item and vs the need), bad quantity, last-unit race, user with no school, 5 prompt injections | E.L., Darrylynn |
| `data/edge_cases/security_items.csv` | Items those cases point at (1 single-unit item, 5 with injection text in the description) | E.L., Darrylynn |
| `data/edge_cases/security_users.csv` | 2 users that must be blocked: no school, unknown school | E.L., Darrylynn |
| `data/resourcewise_seed_data.xlsx` | All data in one workbook for easy reading | Anyone |
| `data/photos/` | Supply photos named `I001.jpg` etc. (1024 px, no EXIF), plus `photo_notes.csv` with a keep / keep_with_note / replace verdict for all 60 | AI image tests |

## Security edge cases

The files give the cases and the expected behavior. The tests that run them belong to E.L. (access and abuse) and Darrylynn (prompt injection). In `security_cases.csv`, `actor_user_id` is who acts, `target_item_id` is the item, and `second_actor_user_id` is the second racer in the last-unit case. Expired and reused handoff codes happen while the app runs, so Xoliswa's reset script creates those, not these files. Injection strings are plain text for the AI to ignore. Edit or add strings freely.

## Held-out items (`eval_only`)

18 of the 60 items (6 per category) have `eval_only = true`. They are used only for scoring. Never use them for prompts, tuning, thresholds, the demo, or as examples shown to the AI.

## Who owns which check

"Is this data correct?" is Ramya's (duplicates, wrong labels, accuracy). "Could someone do this on purpose, or see what they shouldn't?" is E.L.'s or Darrylynn's. If duplicates look deliberate, such as the same user posting repeated duplicates, flag it to E.L.

## The 3 categories

1. `paper_writing`: paper, notebooks, pencils, markers, glue, scissors
2. `books_learning`: textbooks, class sets, flashcards, manipulatives
3. `stem_tech`: calculators, microscopes, rulers, headphones, chargers

Out of scope for now: chemicals, food, furniture, and any device that could hold student data.

Conditions, lowest to highest: `needs_repair`, `usable`, `good`, `new`.

## How the answer key works

- **Items:** `true_category` is the right answer. The AI's guess is compared against it.
- **Needs:** each need has an `expected_item_id` and a `match_type`:
  - `exact`: 18 needs, one item fully satisfies it
  - `partial_quantity`: 4 needs, right item but not enough of it
  - `partial_condition`: 3 needs, right item but lower condition than requested
  - `none`: 5 needs, nothing fits. The AI should say so, not force a match.
  - 20 more `none` needs in `needs_extra.csv` (25 in total), so one false match is 4%, not 20%. Run the AI on these too; `accuracy_eval` warns if their predictions are missing.

## Running the scripts (optional)

Open a terminal **inside this folder** (`cd data-quality`), then:

```
pip install -r requirements.txt
python -m src.data_quality.generate_seed         # rebuild the CSVs (same output every time)
python -m src.data_quality.validate_seed         # check the data is clean
python -m src.data_quality.validate_seed --photos data/photos --allow-missing-photos   # also check photo files
python -m src.data_quality.accuracy_eval --demo  # score a simple keyword baseline
python -m src.data_quality.export_excel          # rebuild the Excel workbook
pytest -v                                        # run the automated checks
```

To score the AI, save its answers as two CSVs and run `accuracy_eval` with `--cat-preds` and `--match-preds`. Formats are in the script's header.

## Starting targets (team to confirm)

Category accuracy 90%+, match top-1 80%+, match top-3 95%+, false matches on no-match needs under 5%. Report per category.

## Notes

- Photo filenames must match item IDs, for example `I001.jpg` for item `I001`.
- Strip GPS/EXIF data from photos before committing. Never commit API keys or `.env` files.
- The category decision is recorded in the team's `Decisions.md`.
- AI assistance was used to draft the scripts and test plan. All content was reviewed and adapted by Ramya.

Questions or blockers: post in #mmc-build.
