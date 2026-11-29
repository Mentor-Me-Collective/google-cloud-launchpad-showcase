from __future__ import annotations

import math
from datetime import date, timedelta
from statistics import mean, pstdev
from typing import Any, Mapping

WEEKDAY_FACTORS: dict[str, tuple[float, ...]] = {
    "bread": (1.1, 1, 1, 1, 1, 1.15, 1.3),
    "tomatoes": (0.8, 1, 1, 1, 1, 1.15, 1.3),
    "milk": (0.8, 1, 1, 1, 1, 1.15, 1.3),
    "yoghurt": (0.8, 1, 1, 1, 1, 1.15, 1.3),
    "eggs": (0.8, 1, 1, 1, 1, 1.15, 1.3),
}

COVER_DAYS: dict[str, int] = {
    "bread": 1,
    "tomatoes": 2,
    "milk": 2,
    "yoghurt": 5,
    "eggs": 7,
}
PACK_SIZE: dict[str, int] = {
    "bread": 6,
    "tomatoes": 1,
    "milk": 10,
    "yoghurt": 6,
    "eggs": 1,
}
DEMAND_BUFFER = 0.2


def forecast_for(
    typical_demand: float,
    image: str,
    target: date,
    sales: list[tuple[date, int]],
) -> tuple[float, int]:
    """Return blended forecast and number of usable outcome observations."""
    first_day = target - timedelta(days=28)
    last_week = target - timedelta(days=7)
    recent = [(day, sold) for day, sold in sales if first_day <= day < target]
    same_weekday = [
        sold
        for day, sold in recent
        if day.weekday() == target.weekday() and day >= target - timedelta(days=28)
    ]
    seven_day = [sold for day, sold in recent if last_week <= day < target]
    factors = WEEKDAY_FACTORS.get(image, WEEKDAY_FACTORS["milk"])
    weekday_factor = factors[(target.weekday() + 1) % 7]
    profile_average = typical_demand * weekday_factor

    weekday_average = mean(same_weekday) if same_weekday else None
    week_average = mean(seven_day) if seven_day else None
    used_profile = weekday_average is None and week_average is None
    if weekday_average is not None and week_average is not None:
        forecast = 0.5 * weekday_average + 0.5 * week_average
    elif weekday_average is not None:
        forecast = weekday_average
    elif week_average is not None:
        forecast = week_average
    else:
        forecast = profile_average
    if forecast <= 0 and profile_average > 0:
        forecast = profile_average
    return max(0.0, forecast), len(recent)


def forecast_components(
    typical_demand: float,
    image: str,
    target: date,
    sales: list[tuple[date, int]],
) -> dict[str, Any]:
    first_day = target - timedelta(days=28)
    last_week = target - timedelta(days=7)
    recent = [(day, sold) for day, sold in sales if first_day <= day < target]
    same_weekday = [sold for day, sold in recent if day.weekday() == target.weekday()]
    seven_day = [sold for day, sold in recent if last_week <= day < target]
    factors = WEEKDAY_FACTORS.get(image, WEEKDAY_FACTORS["milk"])
    weekday_factor = factors[(target.weekday() + 1) % 7]
    weekday_average = mean(same_weekday) if same_weekday else None
    week_average = mean(seven_day) if seven_day else None
    forecast, count = forecast_for(typical_demand, image, target, sales)
    used_profile = (
        (weekday_average is None and week_average is None)
        or (forecast == typical_demand * weekday_factor and (weekday_average or 0) <= 0 and (week_average or 0) <= 0)
    )
    return {
        "forecast": forecast,
        "weekdayAverage": None if weekday_average is None else round(weekday_average, 4),
        "sevenDayAverage": None if week_average is None else round(week_average, 4),
        "profileAverage": round(typical_demand * weekday_factor, 4),
        "observationCount": count,
        "usedProfile": used_profile,
        "historyLabel": "profile" if used_profile else "observed",
    }


def confidence_for(sales: list[tuple[date, int]]) -> str:
    if len(sales) < 7:
        return "Low"
    values = [float(sold) for _, sold in sales]
    average = mean(values)
    if average <= 0:
        return "Low"
    coefficient = pstdev(values) / average
    if coefficient < 0.12:
        return "High"
    if coefficient < 0.22:
        return "Medium"
    return "Low"


def score_outcome(
    sold_out: bool | None,
    units_wasted: int | None,
    expected_waste: int | None,
) -> str:
    if sold_out is None or units_wasted is None or expected_waste is None:
        return "unscored"
    exceeded_expectation = units_wasted > expected_waste
    if sold_out and exceeded_expectation:
        return "mixed"
    if sold_out:
        return "too_little"
    if exceeded_expectation:
        return "too_much"
    return "right"


def _field(row: Mapping[str, Any], *names: str, default: Any = None) -> Any:
    for name in names:
        try:
            val = row[name]
            if val is not None:
                return val
        except (KeyError, IndexError, TypeError):
            continue
    return default


def product_fields(product: Mapping[str, Any]) -> dict[str, Any]:
    return {
        "id": _field(product, "id"),
        "typical_demand": float(_field(product, "typical_demand", "typicalDemand", default=0) or 0),
        "image": _field(product, "image", default="milk"),
        "shelf_life_days": int(_field(product, "shelf_life_days", "shelfLifeDays", default=1) or 1),
        "unit_plural": _field(product, "unit_plural", "unitPlural", default="units"),
    }


def stock_fields(stock: Mapping[str, Any]) -> dict[str, Any]:
    return {
        "units": int(_field(stock, "units", default=0) or 0),
        "expiry_date": _field(stock, "expiry_date", "expiryDate"),
    }


def generate_card(
    product: Mapping[str, Any],
    stock: Mapping[str, Any],
    sales: list[tuple[date, int]],
    card_date: date,
) -> dict[str, Any]:
    product = product_fields(product)
    stock = stock_fields(stock)
    expiry_date = date.fromisoformat(stock["expiry_date"])
    days_left = max(0, (expiry_date - card_date).days)
    forecast, history_count = forecast_for(product["typical_demand"], product["image"], card_date, sales)
    days_sellable = min(max(1, days_left), product["shelf_life_days"])
    projected_demand = forecast * days_sellable
    expected_waste = max(0, round(stock["units"] - projected_demand))
    cover_days = COVER_DAYS.get(product["image"], 5)
    delivery_demand = forecast * cover_days
    pack_size = PACK_SIZE.get(product["image"], 1)
    raw_order_quantity = delivery_demand * (1 + DEMAND_BUFFER)
    order_quantity = min(500, max(pack_size, math.ceil(raw_order_quantity / pack_size) * pack_size))
    confidence = confidence_for(sales)
    base: dict[str, Any] = {
        "id": f'{card_date.isoformat()}-{product["id"]}',
        "productId": product["id"],
        "date": card_date.isoformat(),
        "confidence": confidence,
        "forecast": round(forecast, 2),
        "unitsOnHand": stock["units"],
        "daysToExpiry": days_left,
        "expectedWasteIfNothing": expected_waste,
        "historyCount": history_count,
        "quantity": order_quantity,
    }

    if expected_waste > 0 and days_left <= 1:
        return {
            **base,
            "action": "DISCOUNT",
            "discountPct": 20,
            "reason": f"{expected_waste} {product['unit_plural']} may remain unsold before expiry; discount stock expiring within one day.",
        }
    if expected_waste > 0:
        return {
            **base,
            "action": "MOVE_TO_FRONT",
            "reason": f"{expected_waste} {product['unit_plural']} may remain unsold before expiry; move the earliest-expiry stock to the front.",
        }

    if stock["units"] < delivery_demand:
        return {
            **base,
            "action": "ORDER",
            "reason": f"Forecast demand is {delivery_demand:.1f} units until the next delivery; order {order_quantity} with a 20% buffer.",
        }
    return {
        **base,
        "action": "HOLD",
        "reason": f"{stock['units']} units cover forecast demand until the next delivery; keep the current stock.",
    }
