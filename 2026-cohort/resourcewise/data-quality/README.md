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
| `data/seed/items.csv` | 60 supply listings, 20 per category | Xoliswa (load into app) |
| `data/seed/needs.csv` | 30 needs from other schools | Xoliswa (load into app) |
| `data/seed/answer_key_items.csv` | The correct category for every item | Accuracy tests |
| `data/seed/answer_key_needs.csv` | Expected match for every need | Accuracy tests |
| `data/edge_cases/duplicates.csv` | 5 planted duplicate listings | E.L., Darrylynn |
| `data/edge_cases/wrong_labels.csv` | 5 planted mislabeled listings | E.L., Darrylynn |
| `data/edge_cases/no_match_needs.csv` | 4 needs with no match, out of scope, or too vague | E.L., Darrylynn |
| `data/resourcewise_seed_data.xlsx` | All data in one workbook for easy reading | Anyone |
| `data/photos/` | 30 to 50 supply photos, one per item ID | AI image tests |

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

## Running the scripts (optional)

Open a terminal **inside this folder** (`cd data-quality`), then:

```
pip install -r requirements.txt
python -m src.data_quality.generate_seed         # rebuild the CSVs (same output every time)
python -m src.data_quality.validate_seed         # check the data is clean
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
