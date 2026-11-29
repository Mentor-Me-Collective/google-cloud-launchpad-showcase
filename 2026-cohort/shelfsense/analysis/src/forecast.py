"""
ShelfSense - forecast, action cards and 28-day backtest (SYNTHETIC DATA).

This mirrors the app's backend rules in shelfsense-app/backend/app/domain.py
(forecast_for, generate_card), so the backtest describes what the app actually does.

Forecast (PRD + domain.py):
  50% average of the same weekday over the last 4 weeks
  + 50% average of the last 7 days
  (falls back to the product's typical demand x weekday factor when there is no history)

Action card (domain.py, checked in order; first match wins):
  expected_waste = stock on hand - forecast x days it can still be sold
  1. expected_waste > 0 and expires within 1 day   -> DISCOUNT
  2. expected_waste > 0                            -> MOVE TO FRONT
  3. stock on hand < forecast for today + tomorrow -> ORDER
  4. otherwise                                     -> HOLD

Order quantity (agreed rule, PRD v1.2):
  cover = forecast for the days until the next delivery (minimum 2 days)
  ceil(cover x (1 + BUFFER)) - stock on hand, rounded up to whole packs,
  never below 0, max 500.  BUFFER = 0.20.
  Orders are only delivered on each product's delivery days (data column
  delivery_every_days: bread daily, tomatoes every 2 days, milk every 3, yoghurt and eggs weekly).

Status quo for comparison (owner_by_feel): orders yesterday's sales + 10% "to be safe",
only roughly allowing for stock still on the shelf (counts half of it), no cards.

Run:  python src/forecast.py
Outputs in results/: backtest_summary.csv, backtest_daily.csv, order_rule_test.csv,
                     delivery_sensitivity.csv, robustness_5_seeds.csv, impact_baseline.csv,
                     rule_choice_5_seeds.csv
"""
import math
from pathlib import Path

import pandas as pd

ROOT = Path(__file__).resolve().parents[1]
BUFFER = 0.20          # agreed safety buffer (PRD v1.2)
MAX_ORDER = 500        # PRD cap
TEST_DAYS = 28         # backtest window = last 28 days
WARMUP_DAYS = 28       # the forecast needs 4 weeks of history

# Simulation assumptions (documented in data/README.md)
OWNER_EXTRA = 0.10       # owner adds ~10% "to be safe"
OWNER_SHELF_COUNT = 0.5  # owner only roughly allows for stock on the shelf
FRESH_PICKERS = 0.30     # 30% of customers pick the freshest item, not the oldest


# ---- Forecast (same as domain.py forecast_for) ----------------------------

def forecast_for(history: pd.Series, ahead: int = 0) -> float:
    """history = daily sales in date order ending yesterday; ahead=0 today, 1 tomorrow."""
    n = len(history)
    same_weekday = history.iloc[[n - 7 * k + ahead for k in range(1, 5)]].mean()
    return max(0.0, float(0.5 * same_weekday + 0.5 * history.iloc[-7:].mean()))


def naive(history: pd.Series, ahead: int = 0) -> float:
    return float(history.iloc[-1])


def moving_avg(history: pd.Series, ahead: int = 0) -> float:
    return float(history.iloc[-7:].mean())


def to_packs(units: float, pack: int) -> int:
    return int(math.ceil(units / pack) * pack) if units > 0 else 0


# ---- Order rules compared in the order-rule test ---------------------------

def order_on_demand(need: float, on_hand: int, buffer: float, pack: int) -> int:
    """Agreed rule: buffer on forecast demand, then subtract stock."""
    return min(MAX_ORDER, to_packs(max(0, math.ceil(need * (1 + buffer)) - on_hand), pack))


def order_on_shortfall(need: float, on_hand: int, buffer: float, pack: int) -> int:
    """Rule in domain.py today: buffer on the shortfall only."""
    return min(MAX_ORDER, to_packs(max(0, math.ceil((need - on_hand) * (1 + buffer))), pack))


# ---- Action card (same logic as domain.py generate_card) --------------------

ORDER_ON_EVERY_CARD = True   # PRD: order quantity also shown on Discount / Move-to-front cards


def make_card(history, on_hand, days_left, shelf_life, buffer, pack, order_rule,
              forecast_fn=forecast_for, horizon=2, order_on_every_card=None):
    if order_on_every_card is None:
        order_on_every_card = ORDER_ON_EVERY_CARD
    today = forecast_fn(history, 0)
    days_sellable = min(days_left + 1, shelf_life)
    expected_waste = max(0, round(on_hand - today * days_sellable))
    need = sum(forecast_fn(history, a) for a in range(horizon))
    qty = order_rule(need, on_hand, buffer, pack) if on_hand < need else 0
    if expected_waste > 0:
        action = "DISCOUNT" if days_left <= 1 else "MOVE_TO_FRONT"
        return action, (qty if order_on_every_card else 0), today
    if qty:
        return "ORDER", qty, today
    return "HOLD", 0, today


# ---- Shop simulator --------------------------------------------------------
# Morning: stock check, card, delivery (if it is a delivery day) before opening.
# Day: 70% of customers take the oldest stock, 30% pick the freshest.
# Evening: anything at the end of its shelf life is thrown away.
# Discounts and move-to-front are NOT given extra sales here, so waste
# results are conservative.

def sell(batches, units):
    fresh = round(units * FRESH_PICKERS)
    for order, n in ((list(reversed(batches)), fresh), (batches, units - fresh)):
        for b in order:
            take = min(b[0], n)
            b[0] -= take
            n -= take
        for b in batches:
            take = min(b[0], n)
            b[0] -= take
            n -= take


def simulate(df, method="shelfsense", buffer=BUFFER, order_rule=order_on_demand,
             use_delivery_schedule=True, horizon_mode="until_next", order_on_every_card=None):
    df = df.sort_values("date").reset_index(drop=True)
    shelf_life = int(df["shelf_life_days"].iloc[0])
    price = float(df["price_ngn"].iloc[0])
    kg = float(df["kg_per_unit"].iloc[0])
    pack = int(df["pack_size"].iloc[0])
    every = int(df["delivery_every_days"].iloc[0]) if use_delivery_schedule else 1
    first_day = len(df) - TEST_DAYS - WARMUP_DAYS
    fn = {"shelfsense": forecast_for, "naive": naive, "moving_avg_7d": moving_avg}.get(method, naive)

    batches, log = [], []   # batches: [units, days_left_including_today]
    for t in range(first_day, len(df)):
        history = df["demand_units"].iloc[:t]
        on_hand = sum(u for u, _ in batches)
        days_left = min((d for u, d in batches if u > 0), default=shelf_life) - 1
        delivery_day = (t - first_day) % every == 0

        if method == "owner_by_feel":
            action, today = "BY_FEEL", naive(history)
            qty = to_packs(today * every * (1 + OWNER_EXTRA) - OWNER_SHELF_COUNT * on_hand, pack)
            qty = min(MAX_ORDER, qty)
        else:
            horizon = 2 if horizon_mode == "two_day" else max(2, every)
            action, qty, today = make_card(history, on_hand, days_left, shelf_life,
                                           buffer, pack, order_rule, fn, horizon,
                                           order_on_every_card)
        if not delivery_day:
            qty = 0
        if qty:
            batches.append([qty, shelf_life])

        demand = int(df.at[t, "demand_units"])
        available = sum(u for u, _ in batches)
        sold = min(demand, available)
        sell(batches, sold)
        for b in batches:
            b[1] -= 1
        wasted = sum(u for u, d in batches if d <= 0)
        batches = [b for b in batches if b[1] > 0 and b[0] > 0]

        if t >= len(df) - TEST_DAYS:
            log.append({
                "date": df.at[t, "date"], "product": df.at[t, "product"],
                "method": method, "action": action, "forecast": round(today, 1),
                "ordered": qty, "demand": demand, "sold": sold,
                "lost_sales": demand - sold, "wasted": wasted,
                "waste_value_ngn": wasted * price, "waste_kg": wasted * kg,
                "stockout": demand > available,
            })
    return pd.DataFrame(log)


def wape(actual, forecast):
    return float((actual - forecast).abs().sum() / actual.sum())


def summarise(daily, key):
    rows = []
    for k, d in daily.groupby(key, sort=False):
        rows.append({
            key: k,
            "units_wasted": int(d["wasted"].sum()),
            "waste_value_ngn": int(d["waste_value_ngn"].sum()),
            "waste_kg": round(float(d["waste_kg"].sum()), 1),
            "waste_pct_of_demand": round(100 * d["wasted"].sum() / d["demand"].sum(), 1),
            "stockout_days": int(d["stockout"].sum()),     # product-days out of 140
            "lost_sales_units": int(d["lost_sales"].sum()),
            "wape_pct": round(100 * wape(d["demand"], d["forecast"]), 1),
        })
    return pd.DataFrame(rows)


METHODS = ["owner_by_feel", "naive", "moving_avg_7d", "shelfsense"]


def run_all(sales):
    groups = [g for _, g in sales.groupby("product")]

    daily = pd.concat([simulate(g, m) for g in groups for m in METHODS], ignore_index=True)
    summary = summarise(daily, "method")

    rules = []
    for label, rule, buf in [("10% on shortfall", order_on_shortfall, 0.10),
                             ("10% on demand (PRD v1.1)", order_on_demand, 0.10),
                             ("20% on demand (agreed)", order_on_demand, 0.20),
                             ("30% on demand", order_on_demand, 0.30)]:
        d = pd.concat([simulate(g, "shelfsense", buf, rule) for g in groups], ignore_index=True)
        d["rule"] = label
        rules.append(d)
    order_rules = summarise(pd.concat(rules, ignore_index=True), "rule")

    deliv = []
    for label, sched, mode in [("ShelfSense, cover until next delivery (agreed)", True, "until_next"),
                               ("ShelfSense, fixed 2-day cover", True, "two_day"),
                               ("ShelfSense, if every product could be restocked daily", False, "two_day")]:
        d = pd.concat([simulate(g, "shelfsense", use_delivery_schedule=sched, horizon_mode=mode)
                       for g in groups], ignore_index=True)
        d["scenario"] = label
        deliv.append(d)
    o = pd.concat([simulate(g, "owner_by_feel") for g in groups], ignore_index=True)
    o["scenario"] = "Owner by feel"
    deliv.append(o)
    delivery = summarise(pd.concat(deliv, ignore_index=True), "scenario")

    return daily, summary, order_rules, delivery


ROBUSTNESS_SEEDS = (1, 7, 42, 99, 2026)


def robustness():
    """Repeat owner-by-feel vs ShelfSense on 5 different synthetic datasets.
    Also gives the single baseline waste rate used by the app's Impact tab."""
    from generate_data import generate
    rows = []
    for seed in ROBUSTNESS_SEEDS:
        for _, g in generate(seed).groupby("product"):
            for m in ("owner_by_feel", "shelfsense"):
                d = simulate(g, m)
                d["seed"] = seed
                rows.append(d)
    r = pd.concat(rows, ignore_index=True)
    n = len(ROBUSTNESS_SEEDS)
    table = r.groupby("method", sort=False).apply(lambda d: pd.Series({
        "waste_pct_of_demand": round(100 * d["wasted"].sum() / d["demand"].sum(), 1),
        "waste_value_ngn_per_28_days": int(d["waste_value_ngn"].sum() / n),
        "waste_kg_per_28_days": round(float(d["waste_kg"].sum()) / n, 1),
        "stockout_days_per_28_days": round(float(d["stockout"].sum()) / n, 1),
        "lost_sales_units_per_28_days": round(float(d["lost_sales"].sum()) / n, 1),
        "wape_pct": round(100 * wape(d["demand"], d["forecast"]), 1),
    }), include_groups=False).reset_index()
    owner = r[r["method"] == "owner_by_feel"]
    impact = pd.DataFrame([{
        "baseline_waste_rate": round(owner["wasted"].sum() / owner["demand"].sum(), 3),
        "applies_to": "all five products",
        "source": "owner_by_feel in src/forecast.py, synthetic data, 5 seeds",
        "is_synthetic": True,
    }])
    return table, impact


def rule_choice():
    """Compare order-rule versions over 5 datasets (the evidence for PRD v1.2)."""
    from generate_data import generate
    variants = [
        ("Owner by feel", dict(method="owner_by_feel")),
        ("10% on shortfall, 2-day cover, no order on Discount/Move (before v1.2)",
         dict(buffer=0.10, order_rule=order_on_shortfall, horizon_mode="two_day", order_on_every_card=False)),
        ("10% on shortfall, cover until next delivery, no order on Discount/Move",
         dict(buffer=0.10, order_rule=order_on_shortfall, order_on_every_card=False)),
        ("10% on demand, cover until next delivery, order on every card", dict(buffer=0.10)),
        ("20% on demand, cover until next delivery, order on every card (v1.2)", dict(buffer=0.20)),
        ("30% on demand, cover until next delivery, order on every card", dict(buffer=0.30)),
    ]
    rows = []
    for seed in ROBUSTNESS_SEEDS:
        groups = [g for _, g in generate(seed).groupby("product")]
        for label, kw in variants:
            kw = dict(kw)
            method = kw.pop("method", "shelfsense")
            d = pd.concat([simulate(g, method, **kw) for g in groups], ignore_index=True)
            d["rule"] = label
            rows.append(d)
    r = pd.concat(rows, ignore_index=True)
    n = len(ROBUSTNESS_SEEDS)
    return r.groupby("rule", sort=False).apply(lambda d: pd.Series({
        "waste_pct_of_demand": round(100 * d["wasted"].sum() / d["demand"].sum(), 1),
        "stockout_days_per_28_days": round(float(d["stockout"].sum()) / n, 1),
        "lost_sales_units_per_28_days": round(float(d["lost_sales"].sum()) / n, 1),
    }), include_groups=False).reset_index()


if __name__ == "__main__":
    sales = pd.read_csv(ROOT / "data" / "synthetic_sales.csv")
    daily, summary, order_rules, delivery = run_all(sales)
    robust, impact = robustness()
    choice = rule_choice()
    out = ROOT / "results"
    out.mkdir(exist_ok=True)
    for old in out.glob("*.csv"):
        old.unlink()
    daily.to_csv(out / "backtest_daily.csv", index=False)
    summary.to_csv(out / "backtest_summary.csv", index=False)
    order_rules.to_csv(out / "order_rule_test.csv", index=False)
    impact.to_csv(out / "impact_baseline.csv", index=False)
    robust.to_csv(out / "robustness_5_seeds.csv", index=False)
    choice.to_csv(out / "rule_choice_5_seeds.csv", index=False)
    delivery.to_csv(out / "delivery_sensitivity.csv", index=False)
    pd.set_option("display.width", 200)
    print(f"28-day backtest, SYNTHETIC data ({daily['date'].min()} to {daily['date'].max()}), "
          f"buffer {BUFFER:.0%} on demand\n")
    print(summary.to_string(index=False))
    print("\nOrder rule test (ShelfSense forecast):\n" + order_rules.to_string(index=False))
    print("\nRobustness, average of 5 synthetic datasets:\n" + robust.to_string(index=False))
    print("\nImpact tab baseline:\n" + impact.to_string(index=False))
    print("\nOrder rule choice, average of 5 datasets:\n" + choice.to_string(index=False))
    print("\nDelivery-schedule sensitivity:\n" + delivery.to_string(index=False))
    print("\nCard actions used by ShelfSense:\n" +
          daily[daily.method == "shelfsense"]["action"].value_counts().to_string())
