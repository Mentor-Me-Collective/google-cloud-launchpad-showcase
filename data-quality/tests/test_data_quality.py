"""pytest checks for the data-quality tools. Run from the repo root: pytest -v"""
import pytest

from src.data_quality.accuracy_eval import (
    baseline_predictions, evaluate_categories, evaluate_matching,
)
from src.data_quality.constants import read_csv, write_csv
from src.data_quality.edge_checks import (
    find_duplicates, find_label_problems, is_ambiguous_need, is_out_of_scope,
)
from src.data_quality.generate_seed import write_all
from src.data_quality.validate_seed import validate


@pytest.fixture()
def repo(tmp_path):
    write_all(tmp_path)
    return tmp_path


def test_generator_is_deterministic(tmp_path):
    a, b = tmp_path / "a", tmp_path / "b"
    write_all(a)
    write_all(b)
    for name in ("items.csv", "needs.csv", "answer_key_needs.csv"):
        assert (a / "data/seed" / name).read_bytes() == (b / "data/seed" / name).read_bytes()


def test_clean_seed_passes_validation(repo):
    assert validate(repo / "data/seed") == []


def test_validator_catches_unknown_school(repo):
    path = repo / "data/seed/items.csv"
    rows = read_csv(path)
    rows[0]["school_id"] = "S99"
    write_csv(path, list(rows[0].keys()), rows)
    assert any("unknown school_id" in e for e in validate(repo / "data/seed"))


def test_validator_catches_bad_category_and_quantity(repo):
    path = repo / "data/seed/items.csv"
    rows = read_csv(path)
    rows[1]["category"] = "furniture"
    rows[2]["quantity"] = "-3"
    write_csv(path, list(rows[0].keys()), rows)
    errors = " | ".join(validate(repo / "data/seed"))
    assert "invalid category" in errors and "positive integer" in errors


def test_validator_catches_planted_duplicate(repo):
    path = repo / "data/seed/items.csv"
    rows = read_csv(path)
    clone = {**rows[0], "item_id": "I999", "photo_file": "I999.jpg"}
    write_csv(path, list(rows[0].keys()), rows + [clone])
    assert any("duplicate listings" in e for e in validate(repo / "data/seed"))


def test_validator_checks_photo_files(repo, tmp_path):
    empty = tmp_path / "photos"
    empty.mkdir()
    assert any("photo file not found" in e for e in validate(repo / "data/seed", empty))


def test_duplicate_edge_cases_are_all_flagged(repo):
    items = read_csv(repo / "data/seed/items.csv")
    dups = read_csv(repo / "data/edge_cases/duplicates.csv")
    flags = find_duplicates(items + dups)
    flagged_ids = {i for a, b, _ in flags for i in (a, b)}
    for row in dups:
        assert row["item_id"] in flagged_ids, f"{row['item_id']} ({row['edge_case']}) not flagged"
    assert any(r == "same_photo" for _, _, r in flags)


def test_different_schools_listing_same_title_is_not_a_duplicate():
    a = {"item_id": "A", "school_id": "S01", "title": "Copy paper", "photo_file": "a.jpg"}
    b = {"item_id": "B", "school_id": "S02", "title": "Copy paper", "photo_file": "b.jpg"}
    assert find_duplicates([a, b]) == []


EXPECTED_LABEL_PROBLEM = {
    "XL01": "category_mismatch",
    "XL02": "title_description_conflict",
    "XL03": "unit_mismatch",
    "XL04": "condition_conflict",
    "XL05": "category_mismatch",
}


def test_wrong_label_edge_cases_are_detected(repo):
    for row in read_csv(repo / "data/edge_cases/wrong_labels.csv"):
        assert EXPECTED_LABEL_PROBLEM[row["item_id"]] in find_label_problems(row), row["item_id"]


def test_clean_items_have_no_label_problems(repo):
    for row in read_csv(repo / "data/seed/items.csv"):
        assert find_label_problems(row) == [], row["item_id"]


def test_ambiguous_and_out_of_scope_needs(repo):
    by_id = {r["need_id"]: r for r in read_csv(repo / "data/edge_cases/no_match_needs.csv")}
    assert is_out_of_scope(by_id["XN01"]["description"])
    assert not is_ambiguous_need(by_id["XN02"]["description"])
    assert is_ambiguous_need(by_id["XN03"]["description"])
    assert is_ambiguous_need(by_id["XN04"]["description"])


def test_answer_key_mix(repo):
    from collections import Counter
    mix = Counter(r["match_type"] for r in read_csv(repo / "data/seed/answer_key_needs.csv"))
    assert mix == {"exact": 18, "partial_quantity": 4, "partial_condition": 3, "none": 5}


# ---- accuracy evaluator ----------------------------------------------------
def _truth_and_key(repo):
    truth = {r["item_id"]: r["true_category"] for r in read_csv(repo / "data/seed/answer_key_items.csv")}
    return truth, read_csv(repo / "data/seed/answer_key_needs.csv")


def test_perfect_predictions_score_100(repo):
    truth, key = _truth_and_key(repo)
    preds = {k["need_id"]: [k["expected_item_id"]] for k in key}
    cat, match = evaluate_categories(truth, dict(truth)), evaluate_matching(key, preds)
    assert cat["accuracy"] == 1.0
    assert match["top1"] == 1.0 and match["top3"] == 1.0 and match["false_match_rate"] == 0.0


def test_forced_matches_raise_false_match_rate(repo):
    truth, key = _truth_and_key(repo)
    preds = {k["need_id"]: [k["expected_item_id"] or "I001"] for k in key}
    assert evaluate_matching(key, preds)["false_match_rate"] == 1.0


def test_missing_predictions_count_as_wrong(repo):
    truth, key = _truth_and_key(repo)
    assert evaluate_categories(truth, {})["accuracy"] == 0.0
    assert evaluate_matching(key, {})["top1"] == 0.0


def test_baseline_runs_end_to_end(repo):
    items = read_csv(repo / "data/seed/items.csv")
    needs = read_csv(repo / "data/seed/needs.csv")
    truth, key = _truth_and_key(repo)
    cat_preds, match_preds = baseline_predictions(items, needs)
    assert 0.0 <= evaluate_categories(truth, cat_preds)["accuracy"] <= 1.0
    assert 0.0 <= evaluate_matching(key, match_preds)["top3"] <= 1.0
