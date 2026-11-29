# ShelfSense data and backtest — labelled synthetic mode

**All data in this folder is synthetic.** No real shop sales are used. Real shop records will only be used with the owner's written consent, anonymised.

## How to run

```bash
pip install -r requirements.txt
python src/generate_data.py   # writes data/synthetic_sales.csv (fixed seed, same file every time)
python src/forecast.py        # writes results/*.csv and prints the summary
python src/test_rules.py      # checks the PRD v1.2 card and order rules
```

## What the synthetic data assumes

Products, units, shelf life and prices match the app (`src/data/mock/products.ts` in shelfsense-app).

| Product | Unit | Avg units/weekday | Shelf life | Price (₦) | Pack size | Delivery every |
|---|---|---|---|---|---|---|
| Bread (Agege) | loaf | 18 | 4 days | 1,200 | 1 | 1 day |
| Tomatoes | kg | 9 | 6 days | 1,800 | 1 | 2 days |
| Fresh milk | 1 L carton | 10 | 7 days | 2,200 | 6 | 3 days |
| Yoghurt | cup | 14 | 10 days | 900 | 12 | 7 days |
| Eggs | crate of 30 | 3 | 21 days | 5,500 | 1 | 7 days |

- Weekly pattern (same as the app): Saturday ×1.3, Friday ×1.15, Sunday ×0.8 (bread ×1.1).
- Random day-to-day variation (negative binomial) plus a slow ±10% drift over 140 days.
- The last 28 days (18 Oct – 14 Nov 2026) are the test; the 4 weeks before are warm-up history.
- Pack sizes and delivery days are assumptions. Check them against the interviews.

## How the backtest works

Each product is simulated day by day. Deliveries arrive only on the product's delivery days, before opening. 70% of customers buy the oldest stock and 30% pick the freshest. Anything past its shelf life is thrown away that evening.

| Method | How it orders |
|---|---|
| Owner by feel (status quo) | Yesterday's sales × days until next delivery, +10% "to be safe", only roughly allowing for stock already on the shelf (counts half of it) |
| Naive / 7-day average | Same card and order rules as ShelfSense, with the simpler forecast |
| **ShelfSense** | PRD v1.2 rules, same as the app's `backend/app/domain.py` with the v1.2 order changes |

Discounts and move-to-front are not given extra sales in the simulation, so ShelfSense's waste results are conservative.

## Results

**Headline (average of 5 synthetic datasets, per 28 days, `results/robustness_5_seeds.csv`):**

| | Owner by feel | ShelfSense | Change |
|---|---|---|---|
| Waste (% of demand) | 8.7% | 1.5% | −83% |
| Waste value | ₦165,220 | ₦26,440 | −₦138,780 |
| Waste weight | 60.4 kg | 10.4 kg | −50 kg |
| Stockout days (of 140 product-days) | 15.4 | 6.4 | −58% |
| Lost sales (units) | 94.4 | 29.2 | −69% |
| Forecast error (WAPE) | 42.1% | 29.9% | −12 points |

**Single dataset (seed 42, `results/backtest_summary.csv`):**

| Method | Waste % | Waste ₦ | Stockout days | Lost sales | WAPE |
|---|---|---|---|---|---|
| Owner by feel | 11.6% | 171,600 | 19 | 140 | 35.6% |
| Naive | 11.1% | 168,300 | 17 | 182 | 35.6% |
| 7-day average | 2.8% | 51,200 | 11 | 85 | 29.6% |
| **ShelfSense** | **2.8%** | **51,200** | **8** | **54** | **29.0%** |

The 7-day average is close on waste. Most of the gain comes from counting stock and ordering to a forecast; the weekday pattern mainly reduces stockouts.

## Why the v1.2 rules (averages of 5 datasets, `results/rule_choice_5_seeds.csv`)

| Order rule | Waste % | Stockout days | Lost sales |
|---|---|---|---|
| 10% on shortfall, fixed 2-day cover, no order on Discount/Move cards (code before v1.2) | 0.0% | 50.2 | 401.8 |
| 10% on shortfall, cover until next delivery, no order on Discount/Move cards | 0.3% | 12.0 | 83.4 |
| 10% on demand, cover until next delivery, order on every card | 0.7% | 9.2 | 46.6 |
| **20% on demand, cover until next delivery, order on every card (v1.2)** | **1.5%** | **6.4** | **29.2** |
| 30% on demand, cover until next delivery, order on every card | 2.9% | 5.0 | 22.8 |
| Owner by feel | 8.7% | 15.4 | 94.4 |

- **Cover until the next delivery:** a fixed 2-day order leaves weekly products (yoghurt, eggs) empty for most of the week.
- **Order on every card:** if a Discount card blocks the order on a weekly delivery day, the shop runs out before the next delivery.
- **20% buffer:** clearly fewer stockouts than 10% while keeping waste far below ordering by feel; 30% adds waste for a small gain.

## Impact page baseline

`results/impact_baseline.csv`: ordering by feel wastes **8.7% of demand** (5 datasets). The app uses this one rate for all five products, labelled synthetic. Replace it with the interview or pilot figure once we have one.

## What this does not prove

- It is synthetic: it shows the rules work as designed, not that real shops will save this much.
- The owner-by-feel behaviour, pack sizes and delivery days are assumptions to check against interviews.
- Card accuracy, approval rate and time-to-decide need real usage data.
