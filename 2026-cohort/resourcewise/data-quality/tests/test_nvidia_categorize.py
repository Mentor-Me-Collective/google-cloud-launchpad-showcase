"""No network and no API key needed: tests only the reply parsing."""
from src.data_quality.nvidia_categorize import parse_category


def test_plain_category():
    assert parse_category("stem_tech") == "stem_tech"


def test_picks_the_first_category_named():
    assert parse_category("books_learning, not stem_tech") == "books_learning"


def test_case_and_whitespace():
    assert parse_category("  Paper_Writing\n") == "paper_writing"


def test_unclear_reply_is_unknown():
    assert parse_category("I am not sure") == "unknown"
    assert parse_category("") == "unknown"
    assert parse_category(None) == "unknown"
