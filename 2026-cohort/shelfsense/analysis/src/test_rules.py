"""Rule tests for PRD v1.2. Run: python -m pytest src/test_rules.py -q  (or python src/test_rules.py)"""
import pandas as pd

from forecast import make_card, order_on_demand


def flat(per_day):
    """28 days of identical sales, so the forecast equals per_day every day."""
    return pd.Series([per_day] * 28)


CASES = [
    # name,      on_hand, days_left, shelf, pack, delivery_every, per_day, action,          qty
    ("yoghurt",  20,      8,         10,    12,   7,              14,      "ORDER",         108),
    ("bread",    10,      3,         4,     1,    1,              18,      "ORDER",         34),
    ("milk",     40,      1,         7,     6,    3,              10,      "DISCOUNT",      0),
    ("eggs",     2,       15,        21,    1,    7,              3,       "ORDER",         24),
    ("tomatoes", 30,      5,         6,     1,    2,              9,       "HOLD",          0),
    # extra: expiring stock on a weekly delivery day still gets an order on the card
    ("yoghurt expiring, still short for the week", 40, 1, 10, 12, 7, 14, "DISCOUNT", 84),
]


def test_v12_rules():
    for name, on_hand, days_left, shelf, pack, every, per_day, action, qty in CASES:
        got_action, got_qty, _ = make_card(flat(per_day), on_hand, days_left, shelf,
                                           0.20, pack, order_on_demand, horizon=max(2, every))
        assert (got_action, got_qty) == (action, qty), f"{name}: got {got_action} {got_qty}"


if __name__ == "__main__":
    test_v12_rules()
    print(f"All {len(CASES)} rule cases pass")
