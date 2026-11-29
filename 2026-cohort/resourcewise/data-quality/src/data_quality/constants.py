"""Shared constants and small helpers for the ResourceWise data-quality tools."""
import csv
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

# --- Scope (see docs/categories.md) -----------------------------------------
CATEGORIES = ["paper_writing", "books_learning", "stem_tech"]
CONDITIONS = ["needs_repair", "usable", "good", "new"]  # lowest -> highest
COND_RANK = {c: i for i, c in enumerate(CONDITIONS)}
UNITS = ["ream", "box", "each", "set", "pack"]
MATCH_TYPES = ["exact", "partial_quantity", "partial_condition", "none"]

# --- CSV column layouts ------------------------------------------------------
USER_FIELDS = ["user_id", "name", "email", "school_id", "role"]
ROLES = ["lister", "approver", "admin"]
SCHOOL_FIELDS = ["school_id", "name", "type", "region", "resource_level"]
ITEM_FIELDS = ["item_id", "school_id", "category", "title", "description",
               "quantity", "unit", "condition", "expiry", "photo_file", "status", "eval_only"]
NEED_FIELDS = ["need_id", "school_id", "category", "description", "quantity",
               "min_condition", "needed_by", "status", "eval_only"]

# --- Text helpers ------------------------------------------------------------
STOPWORDS = {
    "a", "an", "the", "of", "for", "and", "or", "to", "with", "in", "on",
    "our", "we", "need", "needs", "needed", "looking", "seeking", "next",
    "term", "classroom", "classrooms", "use",
}


def singular(word):
    """Very naive singularizer; fine as long as it is applied consistently."""
    if len(word) > 3 and word.endswith("s") and not word.endswith("ss"):
        return word[:-1]
    return word


def tokens(text):
    """Lowercase word set with stopwords removed and plurals folded."""
    words = re.findall(r"[a-z0-9]+", str(text).lower())
    return {singular(w) for w in words if w not in STOPWORDS}


def jaccard(a, b):
    return len(a & b) / len(a | b) if (a or b) else 0.0


# --- CSV helpers -------------------------------------------------------------
def read_csv(path):
    with open(path, newline="", encoding="utf-8") as f:
        return list(csv.DictReader(f))


def write_csv(path, fields, rows):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=fields)
        w.writeheader()
        w.writerows(rows)
