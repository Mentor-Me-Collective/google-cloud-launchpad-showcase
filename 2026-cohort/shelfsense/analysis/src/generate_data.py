"""
ShelfSense - synthetic sales generator (LABELLED SYNTHETIC DATA).

Creates data/synthetic_sales.csv: 140 days of daily demand for the 5 MVP
products of a small grocery shop. Nothing here is real shop data. Every
assumption is listed below so judges and teammates can check it.

Run:  python src/generate_data.py
"""
from pathlib import Path

import numpy as np
import pandas as pd

SEED = 42                     # fixed so everyone gets the same file
START_DATE = "2026-06-28"     # 140 days ending 2026-11-14
N_DAYS = 140

# ---- Assumptions (edit here, then re-run) ---------------------------------
# Matched to the app's product list (src/data/mock/products.ts in shelfsense-app):
# base_demand: average units sold on a normal weekday (the app's DEMAND_PROFILE)
# shelf_life: days a delivered batch can be sold (the app's shelfLifeDays)
# price_ngn: price per unit in naira (the app's unitCost)
# pack_size: suppliers sell in packs, so orders are rounded up to whole packs
# delivery_every_days: used only in the delivery-schedule sensitivity test
PRODUCTS = {
    "bread":    {"unit": "loaf",   "base_demand": 18, "shelf_life": 4,  "price_ngn": 1200, "kg_per_unit": 0.5,  "pack_size": 1,  "delivery_every_days": 1},
    "tomatoes": {"unit": "kg",     "base_demand": 9,  "shelf_life": 6,  "price_ngn": 1800, "kg_per_unit": 1.0,  "pack_size": 1,  "delivery_every_days": 2},
    "milk":     {"unit": "carton", "base_demand": 10, "shelf_life": 7,  "price_ngn": 2200, "kg_per_unit": 1.0,  "pack_size": 6,  "delivery_every_days": 3},
    "yoghurt":  {"unit": "cup",    "base_demand": 14, "shelf_life": 10, "price_ngn": 900,  "kg_per_unit": 0.33, "pack_size": 12, "delivery_every_days": 7},
    "eggs":     {"unit": "crate",  "base_demand": 3,  "shelf_life": 21, "price_ngn": 5500, "kg_per_unit": 1.8,  "pack_size": 1,  "delivery_every_days": 7},
}


def weekday_factor(product: str, weekday: int) -> float:
    """Same pattern as the app (Python weekday: Monday=0 ... Sunday=6).
    Saturday is market day; Sunday is quiet except for bread after church."""
    if weekday == 5:
        return 1.30
    if weekday == 4:
        return 1.15
    if weekday == 6:
        return 1.10 if product == "bread" else 0.80
    return 1.00


# Extra day-to-day noise: demand varies around the expected value
# (negative binomial = Poisson with extra spread, closer to real shops).
DISPERSION = 30

# Slow drift so the series is not perfectly flat (+/- ~10% over the period).
TREND_AMPLITUDE = 0.10
# ---------------------------------------------------------------------------


def generate(seed: int = SEED) -> pd.DataFrame:
    rng = np.random.default_rng(seed)
    dates = pd.date_range(START_DATE, periods=N_DAYS, freq="D")
    rows = []
    for product, cfg in PRODUCTS.items():
        phase = rng.uniform(0, 2 * np.pi)
        for i, d in enumerate(dates):
            trend = 1 + TREND_AMPLITUDE * np.sin(2 * np.pi * i / N_DAYS + phase)
            expected = cfg["base_demand"] * weekday_factor(product, d.weekday()) * trend
            # negative binomial with mean = expected
            p = DISPERSION / (DISPERSION + expected)
            demand = int(rng.negative_binomial(DISPERSION, p))
            rows.append({
                "date": d.date().isoformat(),
                "weekday": d.day_name(),
                "product": product,
                "unit": cfg["unit"],
                "demand_units": demand,
                "shelf_life_days": cfg["shelf_life"],
                "price_ngn": cfg["price_ngn"],
                "kg_per_unit": cfg["kg_per_unit"],
                "pack_size": cfg["pack_size"],
                "delivery_every_days": cfg["delivery_every_days"],
                "is_synthetic": True,
            })
    return pd.DataFrame(rows)


if __name__ == "__main__":
    out = Path(__file__).resolve().parents[1] / "data" / "synthetic_sales.csv"
    out.parent.mkdir(exist_ok=True)
    df = generate()
    df.to_csv(out, index=False)
    print(f"Wrote {len(df)} rows to {out}")
    print(df.groupby("product")["demand_units"].describe()[["mean", "min", "max"]].round(1))
