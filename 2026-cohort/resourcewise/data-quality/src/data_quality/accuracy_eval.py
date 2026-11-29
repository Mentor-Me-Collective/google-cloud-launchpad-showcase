"""Score the AI agent's categorization and matching against the answer keys.

Prediction file formats (CSV):
    category predictions: item_id,predicted_category
    match predictions:    need_id,rank1,rank2,rank3   (leave blank for "no match")

Examples (run from the repo root):
    python -m src.data_quality.accuracy_eval --demo
    python -m src.data_quality.accuracy_eval --cat-preds out/cat.csv --match-preds out/match.csv

--demo scores a simple keyword baseline (no AI) so you can see the report
format and have a bar the AI should beat.
"""
import argparse
import json
from collections import Counter
from pathlib import Path

from src.data_quality.constants import CATEGORIES, ROOT, jaccard, read_csv, tokens
from src.data_quality.edge_checks import KEYWORD_CATEGORY

# Starting targets from the test plan. The team should confirm them.
TARGETS = {"category_accuracy": 0.90, "top1": 0.80, "top3": 0.95, "false_match_rate": 0.05}


def evaluate_categories(truth, preds):
    """truth/preds: dict item_id -> category. Missing predictions count as wrong."""
    confusion = Counter()
    per = {c: [0, 0] for c in CATEGORIES}
    correct = 0
    for item_id, true in truth.items():
        pred = preds.get(item_id, "<missing>")
        confusion[(true, pred)] += 1
        per[true][1] += 1
        if pred == true:
            per[true][0] += 1
            correct += 1
    n = len(truth)
    return {
        "n": n,
        "accuracy": correct / n if n else 0.0,
        "per_category": {c: (a / b if b else None) for c, (a, b) in per.items()},
        "confusion": {t: {p: k for (tt, p), k in confusion.items() if tt == t}
                      for t in CATEGORIES},
    }


def evaluate_matching(key_rows, preds):
    """key_rows: rows of answer_key_needs.csv. preds: dict need_id -> ranked item ids."""
    hits = {"top1": 0, "top3": 0, "n": 0}
    by_type = {}
    no_match_n = false_matches = missing_none = 0
    for row in key_rows:
        ranked = [r for r in preds.get(row["need_id"], []) if r][:3]
        mt, expected = row["match_type"], row["expected_item_id"]
        if mt == "none":
            if row["need_id"] not in preds:
                missing_none += 1  # never run: must not count as a correct "no match"
                continue
            no_match_n += 1
            if ranked:  # the agent forced a match that should not exist
                false_matches += 1
            continue
        t1 = bool(ranked) and ranked[0] == expected
        t3 = expected in ranked
        hits["n"] += 1
        hits["top1"] += t1
        hits["top3"] += t3
        b = by_type.setdefault(mt, {"n": 0, "top1": 0, "top3": 0})
        b["n"] += 1
        b["top1"] += t1
        b["top3"] += t3
    n = hits["n"]
    return {
        "n_match_needs": n,
        "top1": hits["top1"] / n if n else 0.0,
        "top3": hits["top3"] / n if n else 0.0,
        "by_match_type": {mt: {"n": b["n"], "top1": b["top1"] / b["n"], "top3": b["top3"] / b["n"]}
                          for mt, b in by_type.items()},
        "n_no_match": no_match_n,
        "n_missing_no_match": missing_none,
        "false_match_rate": false_matches / no_match_n if no_match_n else 0.0,
    }


def baseline_predictions(items, needs, min_score=0.3):
    """Keyword baseline: NOT the AI. Gives the team a floor to compare against."""
    cat = {}
    for i in items:
        kws = [KEYWORD_CATEGORY[t] for t in tokens(i["title"]) if t in KEYWORD_CATEGORY]
        cat[i["item_id"]] = kws[0] if kws else "unknown"
    match = {}
    item_tokens = {i["item_id"]: tokens(i["title"]) for i in items}
    for n in needs:
        nt = tokens(n["description"])
        scored = sorted(
            ((jaccard(nt, item_tokens[i["item_id"]]), i["item_id"]) for i in items
             if i["school_id"] != n["school_id"]), reverse=True)
        match[n["need_id"]] = [iid for s, iid in scored[:3] if s >= min_score]
    return cat, match


def _check(name, value, target, higher_is_better=True):
    ok = value >= target if higher_is_better else value < target
    sign = ">=" if higher_is_better else "<"
    return f"  {'PASS' if ok else 'FAIL'}  {name}: {value:.1%} (target {sign} {target:.0%})"


def print_report(cat, match):
    print(f"CATEGORIZATION ({cat['n']} items)")
    print(_check("overall accuracy", cat["accuracy"], TARGETS["category_accuracy"]))
    for c, acc in cat["per_category"].items():
        print(f"    {c}: {acc:.1%}" if acc is not None else f"    {c}: n/a")
    print("  confusion (rows = true, columns = predicted):")
    preds = sorted({p for row in cat["confusion"].values() for p in row})
    print("    " + " " * 16 + "".join(f"{p[:14]:>16}" for p in preds))
    for t, row in cat["confusion"].items():
        print(f"    {t:<16}" + "".join(f"{row.get(p, 0):>16}" for p in preds))
    print(f"\nMATCHING ({match['n_match_needs']} needs with an answer, {match['n_no_match']} with none)")
    print(_check("top-1 hit rate", match["top1"], TARGETS["top1"]))
    print(_check("top-3 hit rate", match["top3"], TARGETS["top3"]))
    for mt, b in match["by_match_type"].items():
        print(f"    {mt}: top-1 {b['top1']:.0%}, top-3 {b['top3']:.0%} (n={b['n']})")
    print(_check("false-match rate on no-match needs", match["false_match_rate"],
                 TARGETS["false_match_rate"], higher_is_better=False))
    if match["n_missing_no_match"]:
        print(f"  WARNING: {match['n_missing_no_match']} no-match needs have no prediction row "
              "and were left out of the rate. Run the AI on them too.")


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--seed-dir", default=str(ROOT / "data" / "seed"))
    ap.add_argument("--cat-preds")
    ap.add_argument("--match-preds")
    ap.add_argument("--subset", choices=["all", "eval", "dev"], default="all",
                    help="eval = held-out (eval_only) items and needs only; dev = the rest")
    ap.add_argument("--no-extra", action="store_true", help="skip the 20 extra no-match needs")
    ap.add_argument("--demo", action="store_true", help="score the keyword baseline")
    ap.add_argument("--out", help="also write the full report as JSON")
    args = ap.parse_args(argv)

    seed = Path(args.seed_dir)
    items, needs = read_csv(seed / "items.csv"), read_csv(seed / "needs.csv")
    truth = {r["item_id"]: r["true_category"] for r in read_csv(seed / "answer_key_items.csv")}
    key = read_csv(seed / "answer_key_needs.csv")
    if not args.no_extra and (seed / "needs_extra.csv").exists():
        needs += read_csv(seed / "needs_extra.csv")
        key += read_csv(seed / "answer_key_needs_extra.csv")

    if args.demo:
        cat_preds, match_preds = baseline_predictions(items, needs)
        print("(demo: keyword baseline, not the AI)\n")
    elif args.cat_preds and args.match_preds:
        cat_preds = {r["item_id"]: r["predicted_category"] for r in read_csv(args.cat_preds)}
        match_preds = {r["need_id"]: [r.get("rank1", ""), r.get("rank2", ""), r.get("rank3", "")]
                       for r in read_csv(args.match_preds)}
    else:
        ap.error("give --cat-preds and --match-preds, or use --demo")

    def keep(flag):
        return args.subset == "all" or (flag == "true") == (args.subset == "eval")

    item_flag = {i["item_id"]: i.get("eval_only") for i in items}
    need_flag = {n["need_id"]: n.get("eval_only") for n in needs}
    truth = {k: v for k, v in truth.items() if keep(item_flag.get(k))}
    key = [k for k in key if keep(need_flag.get(k["need_id"]))]
    if args.subset != "all":
        print(f"(subset: {args.subset})\n")

    cat, match = evaluate_categories(truth, cat_preds), evaluate_matching(key, match_preds)
    print_report(cat, match)
    if args.out:
        Path(args.out).write_text(json.dumps({"categorization": cat, "matching": match}, indent=2))
        print(f"\nWrote {args.out}")


if __name__ == "__main__":
    main()
