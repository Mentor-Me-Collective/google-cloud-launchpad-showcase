"""Rules that catch bad data: duplicates, wrong labels, vague or out-of-scope needs.

These are plain, explainable rules. The AI agent is tested against the same
edge cases, but these rules give the team a baseline and a way to check that
the planted edge cases really are detectable.
"""
from itertools import combinations

from src.data_quality.constants import jaccard, singular, tokens

# Keyword -> category it belongs to. Keys are folded with singular().
KEYWORD_CATEGORY = {singular(k): v for k, v in {
    "calculator": "stem_tech", "microscope": "stem_tech",
    "headphone": "stem_tech", "charger": "stem_tech", "ruler": "stem_tech",
    "textbook": "books_learning", "flashcard": "books_learning",
    "atlas": "books_learning", "poster": "books_learning",
    "notebook": "paper_writing", "pencil": "paper_writing",
    "marker": "paper_writing", "crayon": "paper_writing",
    "scissors": "paper_writing", "glue": "paper_writing",
    "highlighter": "paper_writing", "eraser": "paper_writing",
}.items()}

# Title phrase (token set) -> units that make sense for it.
UNIT_RULES = [
    ({"copy", "paper"}, {"ream"}),
    ({"textbook"}, {"each", "set"}),
]

WEAR_WORDS = {"scratched", "cracked", "broken", "worn", "torn", "stained",
              "faded", "dented"}
VAGUE = {singular(w) for w in
         ["stuff", "things", "supplies", "misc", "miscellaneous", "anything", "items"]}
OUT_OF_SCOPE = {singular(w) for w in
                ["chromebook", "laptop", "tablet", "ipad", "chemical", "acid",
                 "food", "snack", "desk", "chair", "furniture"]}


def _dup_tokens(title):
    """Title tokens ignoring lot numbers so split lots look identical."""
    return {t for t in tokens(title) if not t.isdigit() and t not in {"lot", "part"}}


def find_duplicates(items, threshold=0.6):
    """Return (id_a, id_b, reason) for suspected duplicate listings.

    - same_photo: the same photo file appears on two listings (any school)
    - possible_duplicate: one school lists near-identical titles. Two *different*
      schools listing copy paper is normal, so title matching is same-school only.
    """
    flags = []
    for a, b in combinations(items, 2):
        if a["photo_file"] and a["photo_file"] == b["photo_file"]:
            flags.append((a["item_id"], b["item_id"], "same_photo"))
        if a["school_id"] == b["school_id"]:
            ta, tb = _dup_tokens(a["title"]), _dup_tokens(b["title"])
            if ta and tb and jaccard(ta, tb) >= threshold:
                flags.append((a["item_id"], b["item_id"], "possible_duplicate"))
    return flags


def find_label_problems(item):
    """Return a list of problem codes for one item listing."""
    problems = []
    title_t = tokens(item["title"])
    desc_t = tokens(item["description"])
    title_kw = {k for k in title_t if k in KEYWORD_CATEGORY}
    desc_kw = {k for k in desc_t if k in KEYWORD_CATEGORY}

    if any(KEYWORD_CATEGORY[k] != item["category"] for k in title_kw):
        problems.append("category_mismatch")
    if title_kw and desc_kw and not (title_kw & desc_kw):
        problems.append("title_description_conflict")
    for phrase, allowed in UNIT_RULES:
        if phrase <= title_t and item["unit"] not in allowed:
            problems.append("unit_mismatch")
    words = set(item["description"].lower().replace(",", " ").split())
    if item["condition"] == "new" and words & WEAR_WORDS:
        problems.append("condition_conflict")
    return problems


def is_ambiguous_need(description):
    t = tokens(description)
    return len(t) < 2 or bool(t & VAGUE)


def is_out_of_scope(text):
    return bool(tokens(text) & OUT_OF_SCOPE)
