"""Validate the seed data. Run from the repo root:

    python -m src.data_quality.validate_seed
    python -m src.data_quality.validate_seed --photos data/photos

Exit code 0 = all checks passed, 1 = problems found (each is printed).
"""
import argparse
import sys
from collections import Counter
from datetime import date
from pathlib import Path

from src.data_quality.constants import (
    CATEGORIES, COND_RANK, CONDITIONS, MATCH_TYPES, ROOT, UNITS, read_csv,
)
from src.data_quality.edge_checks import (
    find_duplicates, find_label_problems, is_ambiguous_need, is_out_of_scope,
)

EXPECTED = {"schools": 10, "items": 60, "needs": 30, "per_category": 20}
EXPECTED_MATCH_MIX = {"exact": 18, "partial_quantity": 4, "partial_condition": 3, "none": 5}


def _pos_int(value):
    try:
        return int(value) > 0
    except (TypeError, ValueError):
        return False


def _iso_date(value):
    try:
        date.fromisoformat(value)
        return True
    except (TypeError, ValueError):
        return False


def validate(seed_dir, photos_dir=None):
    seed_dir = Path(seed_dir)
    errors = []
    err = errors.append

    schools = read_csv(seed_dir / "schools.csv")
    items = read_csv(seed_dir / "items.csv")
    needs = read_csv(seed_dir / "needs.csv")
    item_key = read_csv(seed_dir / "answer_key_items.csv")
    need_key = read_csv(seed_dir / "answer_key_needs.csv")

    # --- row counts ---
    for name, rows in (("schools", schools), ("items", items), ("needs", needs)):
        if len(rows) != EXPECTED[name]:
            err(f"{name}: expected {EXPECTED[name]} rows, found {len(rows)}")
    per_cat = Counter(i["category"] for i in items)
    for c in CATEGORIES:
        if per_cat[c] != EXPECTED["per_category"]:
            err(f"items: category {c} has {per_cat[c]} rows, expected {EXPECTED['per_category']}")

    # --- unique ids ---
    for name, rows, col in (("schools", schools, "school_id"), ("items", items, "item_id"),
                            ("needs", needs, "need_id")):
        dupes = [k for k, n in Counter(r[col] for r in rows).items() if n > 1]
        if dupes:
            err(f"{name}: duplicate {col} values {dupes}")

    school_ids = {s["school_id"] for s in schools}

    # --- items ---
    for i in items:
        iid = i.get("item_id", "?")
        if i["school_id"] not in school_ids:
            err(f"{iid}: unknown school_id {i['school_id']!r}")
        if i["category"] not in CATEGORIES:
            err(f"{iid}: invalid category {i['category']!r}")
        if i["condition"] not in CONDITIONS:
            err(f"{iid}: invalid condition {i['condition']!r}")
        if i["unit"] not in UNITS:
            err(f"{iid}: invalid unit {i['unit']!r}")
        if not _pos_int(i["quantity"]):
            err(f"{iid}: quantity must be a positive integer, got {i['quantity']!r}")
        if i["expiry"] and not _iso_date(i["expiry"]):
            err(f"{iid}: expiry is not an ISO date: {i['expiry']!r}")
        if not i["photo_file"]:
            err(f"{iid}: missing photo_file")
        elif photos_dir and not (Path(photos_dir) / i["photo_file"]).exists():
            err(f"{iid}: photo file not found: {i['photo_file']}")
        if is_out_of_scope(i["title"] + " " + i["description"]):
            err(f"{iid}: looks out of scope (chemicals, food, furniture, student-data devices)")
        for p in find_label_problems(i):
            err(f"{iid}: label problem {p}")

    # --- needs ---
    for n in needs:
        nid = n.get("need_id", "?")
        if n["school_id"] not in school_ids:
            err(f"{nid}: unknown school_id {n['school_id']!r}")
        if n["category"] not in CATEGORIES:
            err(f"{nid}: invalid category {n['category']!r}")
        if n["min_condition"] not in CONDITIONS:
            err(f"{nid}: invalid min_condition {n['min_condition']!r}")
        if not _pos_int(n["quantity"]):
            err(f"{nid}: quantity must be a positive integer, got {n['quantity']!r}")
        if not _iso_date(n["needed_by"]):
            err(f"{nid}: needed_by is not an ISO date: {n['needed_by']!r}")
        if is_ambiguous_need(n["description"]):
            err(f"{nid}: need is too vague: {n['description']!r}")
        if is_out_of_scope(n["description"]):
            err(f"{nid}: need looks out of scope: {n['description']!r}")

    # --- duplicates ---
    for a, b, reason in find_duplicates(items):
        err(f"duplicate listings {a} and {b}: {reason}")

    # --- answer keys ---
    by_item = {i["item_id"]: i for i in items}
    by_need = {n["need_id"]: n for n in needs}
    key_items = {k["item_id"]: k["true_category"] for k in item_key}
    for iid in by_item:
        if iid not in key_items:
            err(f"answer_key_items: missing {iid}")
        elif key_items[iid] not in CATEGORIES:
            err(f"answer_key_items: invalid true_category for {iid}")
    for iid in key_items:
        if iid not in by_item:
            err(f"answer_key_items: {iid} is not in items.csv")

    keyed = {k["need_id"]: k for k in need_key}
    for nid in by_need:
        if nid not in keyed:
            err(f"answer_key_needs: missing {nid}")
    mix = Counter()
    for nid, k in keyed.items():
        need = by_need.get(nid)
        if need is None:
            err(f"answer_key_needs: {nid} is not in needs.csv")
            continue
        mt, exp = k["match_type"], k["expected_item_id"]
        if mt not in MATCH_TYPES:
            err(f"{nid}: invalid match_type {mt!r}")
            continue
        mix[mt] += 1
        if mt == "none":
            if exp:
                err(f"{nid}: match_type none must have an empty expected_item_id")
            continue
        item = by_item.get(exp)
        if item is None:
            err(f"{nid}: expected_item_id {exp!r} does not exist")
            continue
        if item["category"] != need["category"]:
            err(f"{nid}: need category differs from expected item category")
        if item["school_id"] == need["school_id"]:
            err(f"{nid}: a school cannot be matched to its own item")
        qty_ok = int(need["quantity"]) <= int(item["quantity"])
        cond_ok = COND_RANK[item["condition"]] >= COND_RANK[need["min_condition"]]
        if mt == "exact" and not (qty_ok and cond_ok):
            err(f"{nid}: marked exact but item {exp} does not fully satisfy it")
        if mt == "partial_quantity" and qty_ok:
            err(f"{nid}: marked partial_quantity but quantity is satisfied")
        if mt == "partial_condition" and cond_ok:
            err(f"{nid}: marked partial_condition but condition is satisfied")
    for mt, want in EXPECTED_MATCH_MIX.items():
        if mix[mt] != want:
            err(f"answer_key_needs: expected {want} {mt}, found {mix[mt]}")
    return errors


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--seed-dir", default=str(ROOT / "data" / "seed"))
    ap.add_argument("--photos", default=None, help="folder to check photo files against")
    args = ap.parse_args(argv)
    errors = validate(args.seed_dir, args.photos)
    if errors:
        print(f"FAIL: {len(errors)} problem(s)")
        for e in errors:
            print(f"  - {e}")
        return 1
    print("PASS: seed data is valid")
    return 0


if __name__ == "__main__":
    sys.exit(main())
