"""
Domain logic tests.

Covers:
- Forecast blending (weekday + 7-day averages).
- Forecast fallback to profile when no history is available.
- Confidence classification boundaries (PRD: CV < 0.12 → High, < 0.22 → Medium).
- Action card generation for all four action types.
- Outcome scoring labels (right / too_much / too_little / mixed / unscored).
- forecast_components dictionary shape.
- generate_card API contract fields.
"""
from __future__ import annotations

from datetime import date, timedelta

from app.domain import confidence_for, forecast_components, forecast_for, generate_card, score_outcome


# ---------------------------------------------------------------------------
# forecast_for
# ---------------------------------------------------------------------------


def test_forecast_blends_same_weekday_and_seven_day_averages():
    target = date(2026, 3, 2)
    sales = []
    for offset in range(1, 29):
        sold = 10
        if offset in {7, 14, 21, 28}:
            sold = 20 + (28 - offset) // 7 * 2
        sales.append((target - timedelta(days=offset), sold))
    result, count = forecast_for(18, "bread", target, sales)
    weekday_samples = [sold for day, sold in sales if day.weekday() == target.weekday()]
    recent_samples = [sold for day, sold in sales if target - timedelta(days=7) <= day < target]
    assert count == 28
    assert result == (sum(weekday_samples) / len(weekday_samples) + sum(recent_samples) / len(recent_samples)) / 2


def test_forecast_uses_available_history_before_profile_fallback():
    target = date(2026, 3, 2)
    forecast, count = forecast_for(18, "bread", target, [(target - timedelta(days=7), 12)])
    assert forecast == 12
    assert count == 1


def test_forecast_uses_typical_demand_when_no_sales_are_available():
    forecast, count = forecast_for(18, "bread", date(2026, 3, 2), [])
    assert forecast == 18
    assert count == 0


def test_forecast_never_returns_negative():
    # Even with an absurdly large negative-biased set the floor is 0.
    target = date(2026, 3, 2)
    sales = [(target - timedelta(days=i + 1), 0) for i in range(14)]
    forecast, _ = forecast_for(0, "milk", target, sales)
    assert forecast >= 0


def test_zero_sales_history_falls_back_to_positive_product_profile():
    target = date(2026, 3, 2)
    sales = [(target - timedelta(days=i + 1), 0) for i in range(14)]

    yoghurt, _ = forecast_for(14, "yoghurt", target, sales)
    eggs, _ = forecast_for(3, "eggs", target, sales)
    components = forecast_components(14, "yoghurt", target, sales)

    assert yoghurt == 14
    assert eggs == 3
    assert components["usedProfile"] is True


# ---------------------------------------------------------------------------
# confidence_for — boundary tests
# ---------------------------------------------------------------------------


def _make_sales_with_cv(average: float, cv: float, count: int = 14) -> list[tuple[date, int]]:
    """Generate a sales list with the approximate coefficient of variation."""
    target = date(2026, 3, 2)
    std = average * cv
    high = average + std
    low = average - std
    return [
        (target - timedelta(days=i + 1), max(0, round(high if i % 2 == 0 else low)))
        for i in range(count)
    ]


def test_confidence_high_below_cv_12_percent():
    # CV ≈ 0.05 → High
    assert confidence_for(_make_sales_with_cv(average=20.0, cv=0.05)) == "High"


def test_confidence_medium_between_cv_12_and_22_percent():
    # CV ≈ 0.17 → Medium
    assert confidence_for(_make_sales_with_cv(average=20.0, cv=0.17)) == "Medium"


def test_confidence_low_above_cv_22_percent():
    # CV ≈ 0.30 → Low
    assert confidence_for(_make_sales_with_cv(average=20.0, cv=0.30)) == "Low"


def test_confidence_low_when_fewer_than_7_observations():
    target = date(2026, 3, 2)
    sales = [(target - timedelta(days=i + 1), 10) for i in range(6)]
    assert confidence_for(sales) == "Low"


def test_confidence_low_when_average_is_zero():
    target = date(2026, 3, 2)
    sales = [(target - timedelta(days=i + 1), 0) for i in range(14)]
    assert confidence_for(sales) == "Low"


# ---------------------------------------------------------------------------
# score_outcome
# ---------------------------------------------------------------------------


def test_outcome_score_covers_all_prd_labels():
    assert score_outcome(False, 2, 2) == "right"
    assert score_outcome(False, 3, 2) == "too_much"
    assert score_outcome(True, 0, 2) == "too_little"
    assert score_outcome(True, 3, 2) == "mixed"
    assert score_outcome(False, 0, None) == "unscored"


def test_score_outcome_right_when_wasted_equals_expected():
    assert score_outcome(False, 0, 0) == "right"


def test_score_outcome_unscored_when_any_field_is_none():
    assert score_outcome(None, 0, 0) == "unscored"
    assert score_outcome(False, None, 0) == "unscored"
    assert score_outcome(False, 0, None) == "unscored"


# ---------------------------------------------------------------------------
# generate_card — action boundaries and contract fields
# ---------------------------------------------------------------------------


def test_recommendation_selects_near_expiry_actions():
    product = {
        "id": "p-test",
        "unit_plural": "units",
        "typical_demand": 1,
        "image": "milk",
        "shelf_life_days": 7,
    }
    target = date(2026, 3, 2)
    one_day = {"units": 20, "expiry_date": (target + timedelta(days=1)).isoformat()}
    two_days = {"units": 20, "expiry_date": (target + timedelta(days=2)).isoformat()}
    assert generate_card(product, one_day, [], target)["action"] == "DISCOUNT"
    assert generate_card(product, two_days, [], target)["action"] == "MOVE_TO_FRONT"


def test_recommendation_orders_with_buffer_and_cap_or_holds():
    product = {
        "id": "p-test",
        "unit_plural": "units",
        "typical_demand": 10,
        "image": "milk",
        "shelf_life_days": 7,
    }
    target = date(2026, 3, 2)
    long_expiry = {"units": 1, "expiry_date": (target + timedelta(days=6)).isoformat()}
    order = generate_card(product, long_expiry, [], target)
    assert order["action"] == "ORDER"
    assert order["quantity"] == 30

    abundant = {"units": 60, "expiry_date": (target + timedelta(days=6)).isoformat()}
    held = generate_card(product, abundant, [], target)
    assert held["action"] == "HOLD"
    assert held["quantity"] == 30

    high_demand = {**product, "typical_demand": 1000}
    capped = generate_card(high_demand, {**long_expiry, "units": 0}, [], target)
    assert capped["quantity"] == 500


def test_v12_yoghurt_card_discounts_and_orders_84_for_one_day_stock():
    product = {
        "id": "p-yoghurt",
        "unit_plural": "cups",
        "typical_demand": 14,
        "image": "yoghurt",
        "shelf_life_days": 10,
    }
    target = date(2026, 3, 2)
    stock = {"units": 40, "expiry_date": (target + timedelta(days=1)).isoformat()}

    card = generate_card(product, stock, [], target)

    assert card["action"] == "DISCOUNT"
    assert card["discountPct"] == 20
    assert card["quantity"] == 84
    assert card["expectedWasteIfNothing"] == 26


def test_order_quantity_rounds_up_to_a_whole_pack():
    product = {
        "id": "p-pack",
        "unit_plural": "units",
        "typical_demand": 1.1,
        "image": "milk",
        "shelf_life_days": 10,
    }
    target = date(2026, 3, 2)
    stock = {"units": 0, "expiry_date": (target + timedelta(days=8)).isoformat()}

    card = generate_card(product, stock, [], target)

    assert card["quantity"] == 10


def test_delivery_profiles_keep_bread_daily_and_round_milk_to_tens():
    target = date(2026, 3, 2)
    bread = {
        "id": "p-bread",
        "unit_plural": "loaves",
        "typical_demand": 5,
        "image": "bread",
        "shelf_life_days": 4,
    }
    tomatoes = {
        "id": "p-tomatoes",
        "unit_plural": "kg",
        "typical_demand": 9,
        "image": "tomatoes",
        "shelf_life_days": 6,
    }
    milk = {
        "id": "p-milk",
        "unit_plural": "cartons",
        "typical_demand": 23.333,
        "image": "milk",
        "shelf_life_days": 7,
    }
    stock = {"units": 0, "expiry_date": (target + timedelta(days=7)).isoformat()}

    bread_card = generate_card(bread, stock, [], target)
    tomato_card = generate_card(tomatoes, stock, [], target)
    milk_card = generate_card(milk, stock, [], target)

    assert bread_card["quantity"] == 6
    assert tomato_card["quantity"] == 22
    assert milk_card["quantity"] == 60


def test_generate_card_includes_all_prd_contract_fields():
    product = {
        "id": "p-contract",
        "unit_plural": "units",
        "typical_demand": 5,
        "image": "milk",
        "shelf_life_days": 7,
    }
    target = date(2026, 3, 2)
    stock = {"units": 10, "expiry_date": (target + timedelta(days=4)).isoformat()}
    card = generate_card(product, stock, [], target)
    required = {
        "id", "productId", "date", "confidence", "forecast",
        "unitsOnHand", "daysToExpiry", "expectedWasteIfNothing", "action", "quantity",
    }
    assert required <= card.keys()


def test_generate_card_discount_includes_discount_pct():
    product = {"id": "p-d", "unit_plural": "units", "typical_demand": 1, "image": "milk", "shelf_life_days": 7}
    target = date(2026, 3, 2)
    stock = {"units": 20, "expiry_date": (target + timedelta(days=1)).isoformat()}
    card = generate_card(product, stock, [], target)
    assert card["action"] == "DISCOUNT"
    assert card.get("discountPct") == 20


def test_generate_card_order_includes_quantity():
    product = {"id": "p-o", "unit_plural": "units", "typical_demand": 10, "image": "milk", "shelf_life_days": 7}
    target = date(2026, 3, 2)
    stock = {"units": 1, "expiry_date": (target + timedelta(days=6)).isoformat()}
    card = generate_card(product, stock, [], target)
    assert card["action"] == "ORDER"
    assert isinstance(card.get("quantity"), int)
    assert card["quantity"] > 0


# ---------------------------------------------------------------------------
# forecast_components dictionary shape
# ---------------------------------------------------------------------------


def test_forecast_components_returns_all_keys():
    target = date(2026, 3, 2)
    sales = [(target - timedelta(days=i + 1), 10) for i in range(14)]
    result = forecast_components(10.0, "bread", target, sales)
    expected_keys = {
        "forecast",
        "weekdayAverage",
        "sevenDayAverage",
        "profileAverage",
        "observationCount",
        "usedProfile",
        "historyLabel",
    }
    assert expected_keys <= result.keys()


def test_forecast_components_uses_profile_when_no_history():
    target = date(2026, 3, 2)
    result = forecast_components(15.0, "milk", target, [])
    assert result["usedProfile"] is True
    assert result["historyLabel"] == "profile"
    assert result["forecast"] > 0
