"""Ask an NVIDIA vision-language model to suggest a category for each item, then score it.

Run from the data-quality/ folder (virtual environment active):
    python -m src.data_quality.nvidia_categorize --subset dev     # tune the prompt here
    python -m src.data_quality.nvidia_categorize --subset eval    # score ONCE at the end
    python -m src.data_quality.nvidia_categorize --dry-run        # check the wiring, no API calls

The API key is read from the NVIDIA_API_KEY environment variable. It is never written to a file.
Held-out (eval_only) items are never used as examples in the prompt, and their individual
misses are never printed.
Outputs go to nvidia_out/ (not committed): cat_preds_<subset>.csv can be passed to
accuracy_eval --cat-preds.
"""
import argparse
import base64
import csv
import json
import os
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

from src.data_quality.accuracy_eval import evaluate_categories
from src.data_quality.constants import read_csv

URL = "https://integrate.api.nvidia.com/v1/chat/completions"
DEFAULT_MODEL = "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning"
CATS = ["paper_writing", "books_learning", "stem_tech"]
TARGET = 0.90

PROMPT = """You sort donated school supplies into exactly one category.

Categories:
- paper_writing: paper, notebooks, pencils, pens, markers, crayons, glue, scissors, folders, binders
- books_learning: textbooks, novels, class sets, flashcards, posters, atlases, globes, workbooks and journals, and hands-on learning manipulatives such as math blocks, tiles and counters (learning materials, not electronics)
- stem_tech: calculators, microscopes, rulers, measuring tools, lab equipment, headphones, chargers, cables, computer accessories

Listing:
Title: {title}
Description: {description}
{photo_line}
Answer with only one category name: paper_writing, books_learning, or stem_tech."""


def parse_category(reply):
    """First category name that appears in the reply, else 'unknown'."""
    text = (reply or "").lower()
    hits = [(text.find(c), c) for c in CATS if c in text]
    return min(hits)[1] if hits else "unknown"


def call_model(args, item, photo_path):
    photo_line = "A photo of the item is attached." if photo_path else ""
    prompt = PROMPT.format(title=item["title"], description=item["description"], photo_line=photo_line)
    content = [{"type": "text", "text": prompt}]
    if photo_path:
        b64 = base64.b64encode(Path(photo_path).read_bytes()).decode()
        content.append({"type": "image_url", "image_url": {"url": "data:image/jpeg;base64," + b64}})
    body = {"model": args.model, "max_tokens": 1024, "temperature": 0,
            "chat_template_kwargs": {"enable_thinking": False},
            "messages": [{"role": "user", "content": content}]}
    req = urllib.request.Request(
        URL, data=json.dumps(body).encode(), method="POST",
        headers={"Authorization": "Bearer " + os.environ["NVIDIA_API_KEY"],
                 "Content-Type": "application/json"})
    for attempt in range(5):
        try:
            r = json.load(urllib.request.urlopen(req, timeout=120))
            return r["choices"][0]["message"]["content"] or ""
        except urllib.error.HTTPError as e:
            if e.code in (429, 500, 502, 503, 504) and attempt < 4:
                time.sleep(5 * (attempt + 1))  # rate limit or hiccup: wait, then retry
                continue
            sys.exit(f"HTTP {e.code} for {item['item_id']}: {e.read().decode()[:300]}")
        except urllib.error.URLError as e:
            if attempt < 4:
                time.sleep(5)
                continue
            sys.exit(f"Network error for {item['item_id']}: {e.reason}")


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--seed-dir", default="data/seed")
    ap.add_argument("--photos", default="data/photos", help="folder with I001.jpg etc.")
    ap.add_argument("--subset", choices=["eval", "dev", "all"], default="dev")
    ap.add_argument("--model", default=os.environ.get("NVIDIA_MODEL", DEFAULT_MODEL))
    ap.add_argument("--no-photo", action="store_true", help="text only")
    ap.add_argument("--limit", type=int, help="only the first N items (for a quick try)")
    ap.add_argument("--delay", type=float, default=1.7, help="seconds between calls (40/min limit)")
    ap.add_argument("--out-dir", default="nvidia_out", help="where result CSVs go (do not commit)")
    ap.add_argument("--dry-run", action="store_true", help="no API calls; check the wiring only")
    ap.add_argument("--tag", default="", help="added to output file names, e.g. v2")
    args = ap.parse_args()

    if not args.dry_run and not os.environ.get("NVIDIA_API_KEY"):
        sys.exit("NVIDIA_API_KEY is not set in this Terminal window.")

    seed = Path(args.seed_dir)
    items = read_csv(seed / "items.csv")
    if "eval_only" not in items[0]:
        sys.exit("items.csv has no eval_only column. Switch to a branch that has the eval_only change.")
    truth_all = {r["item_id"]: r["true_category"] for r in read_csv(seed / "answer_key_items.csv")}

    def is_eval(r):
        return r["eval_only"].strip().lower() == "true"
    if args.subset == "eval":
        items = [r for r in items if is_eval(r)]
    elif args.subset == "dev":
        items = [r for r in items if not is_eval(r)]
    if args.limit:
        items = items[: args.limit]

    photo_dir = Path(args.photos)
    preds, rows, with_photo = {}, [], 0
    for n, item in enumerate(items, 1):
        photo = photo_dir / f"{item['item_id']}.jpg"
        use_photo = photo.exists() and not args.no_photo
        with_photo += use_photo
        reply = "" if args.dry_run else call_model(args, item, photo if use_photo else None)
        pred = parse_category(reply)
        preds[item["item_id"]] = pred
        rows.append([item["item_id"], truth_all[item["item_id"]], pred, int(use_photo), reply.strip()[:200]])
        print(f"[{n}/{len(items)}] {item['item_id']} -> {pred}", flush=True)
        if not args.dry_run:
            time.sleep(args.delay)

    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    stamp = f"{args.subset}" + (f"_{args.tag}" if args.tag else "")
    with open(out_dir / f"cat_preds_{stamp}.csv", "w", newline="") as f:
        w = csv.writer(f)
        w.writerow(["item_id", "predicted_category"])
        w.writerows([[i, p] for i, p in preds.items()])
    with open(out_dir / f"details_{stamp}.csv", "w", newline="") as f:
        w = csv.writer(f)
        w.writerow(["item_id", "true_category", "predicted", "used_photo", "model_reply"])
        w.writerows(rows)

    truth = {i: truth_all[i] for i in preds}
    res = evaluate_categories(truth, preds)
    print(f"\nNVIDIA category suggestion, subset = {args.subset}, model = {args.model}")
    print(f"items: {res['n']}  (with photo: {with_photo}, text only: {res['n'] - with_photo})")
    ok = res["accuracy"] >= TARGET
    print(f"  {'PASS' if ok else 'FAIL'}  overall accuracy: {res['accuracy']:.1%} (target >= {TARGET:.0%})")
    for c, acc in res["per_category"].items():
        print(f"    {c}: {acc:.1%}" if acc is not None else f"    {c}: n/a")
    if args.subset != "eval":  # never list individual misses on the held-out set
        wrong = [r for r in rows if r[1] != r[2]]
        for r in wrong:
            print(f"    miss: {r[0]} true={r[1]} predicted={r[2]}")
    print(f"\nFiles written to {out_dir}")


if __name__ == "__main__":
    main()
