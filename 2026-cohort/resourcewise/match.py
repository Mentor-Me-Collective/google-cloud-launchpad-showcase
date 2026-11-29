import csv, os, re

SEED = os.path.join("data-quality", "data", "seed")
COND = {"needs_repair": 1, "usable": 2, "good": 3, "like_new": 4, "new": 5}
STOP = {"with", "from", "that", "this", "your", "have", "need", "needs", "our",
        "for", "and", "the", "size", "each", "per", "set", "sets", "type",
        "paper", "pad", "pack", "book", "sheet", "ruled", "assorted", "color",
        "inch", "classroom", "student", "supply", "supplie", "use", "all", "can",
        "looking", "seeking", "next", "term"}

def read(name):
    with open(os.path.join(SEED, name), newline="", encoding="utf-8-sig") as f:
        return list(csv.DictReader(f))

def words(text):
    out = set()
    for w in re.findall(r"[a-z]+", (text or "").lower()):
        if len(w) >= 3:
            w = w[:-1] if w.endswith("s") and len(w) > 3 else w
            if w not in STOP:
                out.add(w)
    return out

items = [i for i in read("items.csv") if i["status"] == "available"]
needs = read("needs.csv") + read("needs_extra.csv")
title = {i["item_id"]: i["title"] for i in items}
for i in items:
    i["words"] = words(i["title"] + " " + i["description"])

def run(require_qty, require_cond):
    rows, review, blanks = [], [], 0
    for n in needs:
        nw = words(n["description"])
        q = int(n["quantity"])
        scored = []
        for i in items:
            if not nw or not nw <= i["words"]:
                continue
            if i["category"] != n["category"] or i["school_id"] == n["school_id"]:
                continue
            if require_cond and COND.get(i["condition"], 0) < COND.get(n["min_condition"], 0):
                continue
            if i["expiry"] and i["expiry"] < n["needed_by"]:
                continue
            if require_qty and int(i["quantity"]) < q:
                continue
            scored.append((int(i["quantity"]) >= q, int(i["quantity"]), i["item_id"]))
        scored.sort(reverse=True)
        ids = [s[2] for s in scored[:3]]
        if not ids:
            blanks += 1
        rows.append([n["need_id"]] + (ids + ["", "", ""])[:3])
        review.append([n["need_id"], n["description"]] + [title[x] for x in ids])
    return rows, review, blanks

print("Blank (no-match) counts by rule:")
for rq in (True, False):
    for rc in (True, False):
        print("  quantity required:", rq, "| condition required:", rc,
              "->", run(rq, rc)[2])

rows, review, blanks = run(False, False)
with open("match_results.csv", "w", newline="", encoding="utf-8") as f:
    w = csv.writer(f)
    w.writerow(["need_id", "rank1", "rank2", "rank3"])
    w.writerows(rows)
with open("match_review.csv", "w", newline="", encoding="utf-8") as f:
    w = csv.writer(f)
    w.writerow(["need_id", "need_description", "item1", "item2", "item3"])
    w.writerows(review)

print()
print("match_results.csv written (quantity = preference only, condition required)")
print("Lines (with header):", len(rows) + 1)
print("Needs with no match (blank ranks):", blanks)
