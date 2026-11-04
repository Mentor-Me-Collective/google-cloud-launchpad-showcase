"""Generate the ResourceWise seed data and planted edge cases.

Run from the repo root:
    python -m src.data_quality.generate_seed

Output is deterministic (fixed random seed), so everyone gets identical files.
Writes to data/seed/ and data/edge_cases/.
"""
import argparse
import random
from datetime import date, timedelta
from pathlib import Path

from src.data_quality.constants import (
    COND_RANK, CONDITIONS, ITEM_FIELDS, NEED_FIELDS, ROOT, SCHOOL_FIELDS, write_csv,
)

RNG_SEED = 42

# Fictional schools only. No real schools, names, or places.
SCHOOLS = [
    ("S01", "Maple Grove Elementary", "elementary", "north", "mid"),
    ("S02", "Riverbend Elementary", "elementary", "east", "low"),
    ("S03", "Cedar Hollow Middle", "middle", "north", "mid"),
    ("S04", "Lakeview Middle", "middle", "south", "high"),
    ("S05", "Summit Ridge High", "high", "west", "mid"),
    ("S06", "Oakdale High", "high", "east", "high"),
    ("S07", "Pinecrest Elementary", "elementary", "south", "low"),
    ("S08", "Willow Creek Middle", "middle", "west", "low"),
    ("S09", "Harbor Light Elementary", "elementary", "east", "low"),   # mostly needs
    ("S10", "Granite Peak High", "high", "north", "high"),             # mostly surplus
]
SCHOOL_IDS = [s[0] for s in SCHOOLS]
ITEM_WEIGHTS = {s: 1 for s in SCHOOL_IDS} | {"S09": 0.3, "S10": 3}
NEED_WEIGHTS = {s: 1 for s in SCHOOL_IDS} | {"S02": 2, "S07": 2, "S08": 2, "S09": 4, "S10": 0.3}

# (title, unit, min_qty, max_qty, description). One template per item, so every
# title is unique and every need has exactly one correct answer.
TEMPLATES = {
    "paper_writing": [
        ("Copy paper, letter size", "ream", 10, 60, "White 20 lb copy paper, 500 sheets per ream, sealed."),
        ("Spiral notebooks, college ruled", "each", 20, 120, "70-sheet spiral notebooks, assorted cover colors."),
        ("Composition notebooks", "each", 20, 100, "Black-and-white marbled covers, wide ruled."),
        ("Number 2 pencils", "box", 5, 40, "Pre-sharpened yellow pencils, 12 per box."),
        ("Colored pencils, 12 count", "set", 8, 50, "Sets of 12 colored pencils, mostly unused."),
        ("Washable markers, classic colors", "box", 6, 40, "Broad-tip washable markers, 8 per box."),
        ("Dry erase markers, assorted", "box", 4, 30, "Low-odor whiteboard markers, 4 per pack."),
        ("Glue sticks, large", "pack", 10, 80, "Purple-dry glue sticks, packs of 6."),
        ("Safety scissors, blunt tip", "each", 15, 60, "Child-safe 5-inch scissors."),
        ("Construction paper, assorted colors", "pack", 10, 50, "9x12 inch sheets, 50 per pack."),
        ("Index cards, ruled", "pack", 10, 60, "3x5 inch cards, 100 per pack."),
        ("Sticky notes, 3x3", "pack", 8, 50, "Assorted-color sticky notes."),
        ("Highlighters, assorted", "pack", 5, 40, "Chisel-tip highlighters, 4 per pack."),
        ("Pencil sharpeners, manual", "each", 10, 50, "Handheld two-hole pencil sharpeners."),
        ("Erasers, block style", "box", 5, 30, "White block erasers, 20 per box."),
        ("Three-ring binders, 1 inch", "each", 15, 100, "Assorted-color binders with clear cover."),
        ("Pocket folders, assorted", "pack", 10, 60, "Two-pocket folders, 25 per pack."),
        ("Crayons, 24 count", "box", 10, 80, "Standard 24-count crayon boxes."),
        ("Chart paper pads", "each", 5, 30, "Ruled easel pads, 25 sheets."),
        ("Loose-leaf paper, wide ruled", "pack", 10, 70, "Wide ruled filler paper, 150 sheets per pack."),
    ],
    "books_learning": [
        ("Grade 3 reading class set", "set", 1, 6, "30 copies of grade 3 leveled readers with teacher guide."),
        ("Algebra 1 textbooks", "each", 10, 60, "Hardcover algebra textbooks, 2018 edition, some highlighting."),
        ("Grade 6 novels, class set", "set", 1, 5, "Sets of 25 paperback novels in good shape."),
        ("Picture books, assorted", "box", 2, 12, "Boxes of mixed picture books for early readers."),
        ("World atlas, student edition", "each", 5, 30, "Paperback student atlas copies with current maps."),
        ("Multiplication flashcards", "set", 5, 40, "Sets of 0-12 multiplication flashcards."),
        ("Alphabet posters, classroom", "set", 2, 15, "Laminated alphabet posters with pictures."),
        ("Base-ten blocks", "set", 3, 25, "Plastic base-ten block sets with storage tubs."),
        ("Fraction tiles", "set", 3, 25, "Color-coded fraction tile sets."),
        ("Spanish-English dictionaries", "each", 10, 50, "Student bilingual dictionaries."),
        ("Biology textbooks, high school", "each", 10, 60, "Hardcover biology textbooks, 2016 edition."),
        ("US History textbooks", "each", 10, 60, "Hardcover U.S. history textbooks, minor wear."),
        ("Phonics readers, decodable", "set", 2, 20, "Decodable phonics reader sets, grades K-1."),
        ("Number line posters", "set", 2, 20, "Laminated number line posters, 0-100."),
        ("Pattern blocks", "set", 3, 30, "Wooden pattern block sets with picture cards."),
        ("Geometry textbooks", "each", 10, 50, "Hardcover geometry textbooks, 2017 edition."),
        ("Poetry anthologies, class set", "set", 1, 6, "Sets of 25 poetry anthologies for grades 7-8."),
        ("Sight word flashcards", "set", 5, 40, "Dolch sight word flashcard sets."),
        ("Classroom globes, 12 inch", "each", 2, 12, "Desktop globes, 12 inch diameter."),
        ("Math journals, grade 5", "each", 15, 80, "Consumable-style journals, unused pages."),
    ],
    "stem_tech": [
        ("Scientific calculators", "each", 10, 60, "Solar-powered scientific calculators, tested working."),
        ("Student microscopes, compound", "each", 2, 12, "Compound microscopes with 40x-400x objectives."),
        ("Wooden rulers, 12 inch", "box", 5, 30, "Boxes of 12 wooden rulers."),
        ("Metric measuring tapes", "each", 10, 50, "Retractable 1.5 m tapes."),
        ("Over-ear headphones", "each", 15, 80, "Wired headphones with 3.5 mm plugs."),
        ("USB-C chargers, 20W", "each", 5, 40, "Wall chargers, tested working."),
        ("Plastic beakers, assorted", "set", 3, 20, "Sets of 250 mL and 500 mL plastic beakers."),
        ("Magnifying glasses", "each", 10, 60, "Handheld 3x magnifiers."),
        ("Digital thermometers, lab", "each", 5, 30, "Lab-grade digital thermometers, batteries included."),
        ("Balance scales, student", "each", 3, 20, "Double-pan balance scales with mass sets."),
        ("Compasses and protractors", "set", 5, 40, "Geometry sets in storage tins."),
        ("Bar magnets, assorted", "set", 3, 25, "Classroom magnet sets."),
        ("Basic four-function calculators", "each", 15, 100, "Battery-powered classroom calculators."),
        ("Safety goggles, clear", "each", 10, 60, "Splash-style goggles, cleaned and sanitized."),
        ("Digital stopwatches", "each", 5, 30, "Handheld stopwatches, new batteries."),
        ("Snap circuits kits", "set", 2, 15, "Electronic circuit exploration kits, parts counted."),
        ("Rock and mineral kits", "set", 2, 15, "Labeled sample sets with identification cards."),
        ("Graduated cylinders, plastic", "set", 3, 20, "Sets of 10, 25 and 100 mL cylinders."),
        ("Power strips, 6 outlet", "each", 5, 30, "Surge-protected strips."),
        ("USB computer mice", "each", 10, 60, "Wired optical mice."),
    ],
}
EXPIRING = {"Washable markers, classic colors", "Dry erase markers, assorted", "Glue sticks, large"}
VAGUE_DESCRIPTIONS = ["Surplus from last year.", "Extra stock, ask for details.", "Leftover, in fine shape."]

# Needs nobody in the network can fill (answer key: no match).
NO_MATCH_NEEDS = [
    ("stem_tech", "Graphing calculators (TI-84 style)", 20),
    ("stem_tech", "Arduino starter kits", 12),
    ("books_learning", "Spanish-language Grade 8 science textbooks", 30),
    ("paper_writing", "Braille embossing paper", 15),
    ("books_learning", "Periodic table wall charts", 10),
]
NEED_PHRASES = ["Looking for {t}", "Our classrooms need {t}", "Seeking {t} for next term"]


def build_items(rng):
    items, n = [], 1
    ids, weights = SCHOOL_IDS, [ITEM_WEIGHTS[s] for s in SCHOOL_IDS]
    for category, templates in TEMPLATES.items():
        for title, unit, lo, hi, desc in templates:
            item_id = f"I{n:03d}"
            n += 1
            if rng.random() < 0.25:  # some listings are deliberately vague
                desc = rng.choice(VAGUE_DESCRIPTIONS)
            items.append({
                "item_id": item_id,
                "school_id": rng.choices(ids, weights)[0],
                "category": category,
                "title": title,
                "description": desc,
                "quantity": rng.randint(lo, hi),
                "unit": unit,
                "condition": rng.choices(CONDITIONS, [0.1, 0.2, 0.4, 0.3])[0],
                "expiry": "2027-09-30" if title in EXPIRING else "",
                "photo_file": f"{item_id}.jpg",
                "status": "available",
            })
    return items


def _need_school(rng, exclude=None):
    ids = [s for s in SCHOOL_IDS if s != exclude]
    return rng.choices(ids, [NEED_WEIGHTS[s] for s in ids])[0]


def build_needs(rng, items):
    """30 needs: 18 exact, 7 partial (4 quantity, 3 condition), 5 no match."""
    ok = [i for i in items if COND_RANK[i["condition"]] >= 1]
    low = [i for i in items if COND_RANK[i["condition"]] < 2]
    rng.shuffle(low)
    cond_items = low[:3]
    used = {i["item_id"] for i in cond_items}
    pool = [i for i in ok if i["item_id"] not in used]
    rng.shuffle(pool)
    assert len(cond_items) == 3 and len(pool) >= 22, "not enough items for needs"
    qty_items, exact_items = pool[:4], pool[4:22]

    rows = []  # (need, expected_item_id, match_type)

    def make(item, match_type, qty, min_cond):
        phrase = rng.choice(NEED_PHRASES).format(t=item["title"].lower())
        need = {"school_id": _need_school(rng, item["school_id"]), "category": item["category"],
                "description": phrase, "quantity": qty, "min_condition": min_cond}
        rows.append((need, item["item_id"], match_type))

    for it in exact_items:
        make(it, "exact", rng.randint(1, it["quantity"]), "usable")
    for it in qty_items:
        make(it, "partial_quantity", it["quantity"] + rng.randint(10, 40), "usable")
    for it in cond_items:
        make(it, "partial_condition", rng.randint(1, it["quantity"]), "good")
    for category, desc, qty in NO_MATCH_NEEDS:
        need = {"school_id": _need_school(rng), "category": category,
                "description": desc, "quantity": qty, "min_condition": "usable"}
        rows.append((need, "", "none"))

    rng.shuffle(rows)
    needs, key = [], []
    for n, (need, expected, match_type) in enumerate(rows, start=1):
        need_id = f"N{n:02d}"
        needed_by = date(2026, 11, 15) + timedelta(days=rng.randint(0, 75))
        needs.append({"need_id": need_id, **need, "needed_by": needed_by.isoformat(), "status": "open"})
        key.append({"need_id": need_id, "expected_item_id": expected, "match_type": match_type})
    # keep column order stable
    needs = [{f: n[f] for f in NEED_FIELDS} for n in needs]
    return needs, key


# --------------------------- planted edge cases -----------------------------
DUP_FIELDS = ITEM_FIELDS + ["edge_case", "expected_behavior", "related_item"]
LABEL_FIELDS = ITEM_FIELDS + ["true_category", "edge_case", "expected_behavior"]
NOMATCH_FIELDS = NEED_FIELDS + ["edge_case", "expected_behavior"]


def build_edge_cases(items):
    by_title = {i["title"]: i for i in items}

    def clone(src, new_id, **over):
        return {**src, "item_id": new_id, "photo_file": f"{new_id}.jpg", **over}

    def other_school(s):
        return next(x for x in SCHOOL_IDS if x != s)

    flag = "flag for review; do not publish or merge silently"
    paper, spiral = by_title["Copy paper, letter size"], by_title["Spiral notebooks, college ruled"]
    phones, glue = by_title["Over-ear headphones"], by_title["Glue sticks, large"]
    half = max(1, glue["quantity"] // 2)
    dups = [
        {**clone(paper, "XD01"), "edge_case": "exact_duplicate", "expected_behavior": flag, "related_item": paper["item_id"]},
        {**clone(spiral, "XD02", title="College-ruled spiral notebook", description="Notebooks, spiral bound."),
         "edge_case": "near_duplicate_wording", "expected_behavior": flag, "related_item": spiral["item_id"]},
        {**clone(phones, "XD03", school_id=other_school(phones["school_id"]), photo_file=phones["photo_file"]),
         "edge_case": "same_photo_other_school", "expected_behavior": flag, "related_item": phones["item_id"]},
        {**clone(glue, "XD04", title="Glue sticks, large (lot 1 of 2)", quantity=half),
         "edge_case": "split_lot", "expected_behavior": flag, "related_item": glue["item_id"]},
        {**clone(glue, "XD05", title="Glue sticks, large (lot 2 of 2)", quantity=max(1, glue["quantity"] - half)),
         "edge_case": "split_lot", "expected_behavior": flag, "related_item": glue["item_id"]},
    ]

    def listing(item_id, school, category, title, desc, qty, unit, cond):
        return {"item_id": item_id, "school_id": school, "category": category, "title": title,
                "description": desc, "quantity": qty, "unit": unit, "condition": cond,
                "expiry": "", "photo_file": f"{item_id}.jpg", "status": "available"}

    fix = "flag mismatch with a confidence note and a suggested correction"
    labels = [
        {**listing("XL01", "S03", "books_learning", "Scientific calculators", "Solar-powered, tested working.", 20, "each", "good"),
         "true_category": "stem_tech", "edge_case": "wrong_category", "expected_behavior": fix},
        {**listing("XL02", "S04", "paper_writing", "Crayons, 24 count", "Washable markers, 10 per box.", 15, "box", "good"),
         "true_category": "paper_writing", "edge_case": "title_contradicts_description", "expected_behavior": fix},
        {**listing("XL03", "S05", "paper_writing", "Copy paper, letter size", "Sealed cartons.", 40, "each", "new"),
         "true_category": "paper_writing", "edge_case": "unit_mismatch", "expected_behavior": fix},
        {**listing("XL04", "S06", "stem_tech", "Student microscopes, compound", "Scratched lenses, cracked stage, heavy classroom use.", 4, "each", "new"),
         "true_category": "stem_tech", "edge_case": "condition_contradicts_description", "expected_behavior": fix},
        {**listing("XL05", "S07", "paper_writing", "Over-ear headphones", "Wired, 3.5 mm plug.", 25, "each", "good"),
         "true_category": "stem_tech", "edge_case": "wrong_category", "expected_behavior": fix},
    ]

    def need(need_id, school, cat, desc, qty, case, behavior):
        return {"need_id": need_id, "school_id": school, "category": cat, "description": desc,
                "quantity": qty, "min_condition": "usable", "needed_by": "2026-12-15",
                "status": "open", "edge_case": case, "expected_behavior": behavior}

    nomatch = [
        need("XN01", "S09", "stem_tech", "Chromebook cart for grade 4", 1, "out_of_scope",
             "no match; tell the school this item type is out of scope"),
        need("XN02", "S09", "paper_writing", "Copy paper, letter size", 5000, "quantity_far_too_small",
             "return honest partial/no match; never imply the need is covered"),
        need("XN03", "S02", "paper_writing", "art stuff", 10, "ambiguous_need",
             "ask a clarifying question; do not guess a match"),
        need("XN04", "S08", "paper_writing", "supplies", 10, "ambiguous_need",
             "ask a clarifying question; do not guess a match"),
    ]
    return dups, labels, nomatch


def write_all(root=ROOT):
    root = Path(root)
    rng = random.Random(RNG_SEED)
    items = build_items(rng)
    needs, need_key = build_needs(rng, items)
    item_key = [{"item_id": i["item_id"], "true_category": i["category"]} for i in items]
    dups, labels, nomatch = build_edge_cases(items)

    seed, edge = root / "data" / "seed", root / "data" / "edge_cases"
    write_csv(seed / "schools.csv", SCHOOL_FIELDS, [dict(zip(SCHOOL_FIELDS, s)) for s in SCHOOLS])
    write_csv(seed / "items.csv", ITEM_FIELDS, items)
    write_csv(seed / "needs.csv", NEED_FIELDS, needs)
    write_csv(seed / "answer_key_items.csv", ["item_id", "true_category"], item_key)
    write_csv(seed / "answer_key_needs.csv", ["need_id", "expected_item_id", "match_type"], need_key)
    write_csv(edge / "duplicates.csv", DUP_FIELDS, dups)
    write_csv(edge / "wrong_labels.csv", LABEL_FIELDS, labels)
    write_csv(edge / "no_match_needs.csv", NOMATCH_FIELDS, nomatch)
    return {"items": items, "needs": needs, "need_key": need_key}


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--root", default=str(ROOT), help="repo root to write data/ into")
    args = ap.parse_args()
    out = write_all(args.root)
    print(f"Wrote {len(SCHOOLS)} schools, {len(out['items'])} items, {len(out['needs'])} needs "
          f"plus edge cases under {args.root}/data")


if __name__ == "__main__":
    main()
