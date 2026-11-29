# Data Quality Test Plan: Accuracy and Edge Cases

Owner: Ramya. Nov 3-4. Targets are starting points for the team to confirm.

## Accuracy tests

| Test area | What it checks | Metric | Suggested target |
|---|---|---|---|
| Categorization (photo) | Right category from image alone | Accuracy, per-category plus confusion matrix | 90%+ |
| Categorization (text) | Right category from title and description | Accuracy | 95%+ |
| Attribute extraction | Quantity, unit, and condition read correctly | Field-level accuracy | 85%+ |
| Matching | Correct item suggested for a need | Top-1 and top-3 hit rate | 80% / 95% |
| Match restraint | No forced matches | False-match rate on no-match needs | Under 5% |

Report results per category, because an average can hide one weak category. Rerun the full set after any model or prompt change to catch regressions.

## Data edge cases

Planted in `data/edge_cases/`. For each, record expected behavior, actual behavior, and pass/fail.

**Duplicate listings** (`duplicates.csv`): exact duplicate, reworded near-duplicate, same photo reposted by two schools, one lot split across two listings. *Expected:* flagged for review, not silently merged or published.

**Wrong labels** (`wrong_labels.csv`): calculator filed under books, headphones filed under paper, markers described under a crayons title, copy paper counted in "each", a "new" item described as cracked. *Expected:* the AI flags the mismatch with a confidence note and a suggested correction.

**Needs with no match** (`no_match_needs.csv` and the 5 `none` rows in `answer_key_needs.csv`): nothing in the network, quantity far too small, out-of-scope item, ambiguous need ("art stuff"). *Expected:* "no match" returned honestly. Ambiguous needs prompt a clarifying question.

## Results log

| Edge case | Expected | Actual | Pass/Fail |
|---|---|---|---|
| | | | |
