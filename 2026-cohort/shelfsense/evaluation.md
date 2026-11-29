# ShelfSense evaluation

Sections 1 and 2 by Moses Okunlola; section 3 by Seuna Berners-Lee Christina, from her live model evaluation of 23 Nov 2026.

This evaluation answers three questions:
1. Do the rules cut waste without emptying the shelf? (backtest)
2. Can a shop owner use the app? (usability test)
3. Can the AI reason on each card be trusted? (AI evaluation)

> **Every number in sections 1 and 3 comes from synthetic data.** Section 2 uses real testers.

---

## 1. Backtest: do the rules work?

### Set-up

| Item | Choice | Why |
|---|---|---|
| Data | 140 days of generated daily demand for 5 products, made by `src/generate_data.py` | No shop we interviewed keeps sales records |
| Products | Bread, tomatoes, fresh milk, yoghurt, eggs, with each product's real shelf life, price, pack size and delivery schedule | Matches the app's products |
| Demand pattern | Weekday effect (Sat ×1.3, Fri ×1.15, Sun ×0.8), a slow trend and day-to-day noise | Our assumption about busy days; not measured |
| Test window | Last 28 days; the 28 days before that are warm-up history | The forecast needs 4 weeks of history |
| Repeats | 5 datasets (seeds 1, 7, 42, 99, 2026), results averaged | One dataset can be lucky |
| Selling | 70% of customers take the oldest stock, 30% pick the freshest | Customers pick fresh stock, so older items expire on the shelf |
| Deliveries | Bread daily, tomatoes every 2 days, milk every 3 days, yoghurt and eggs weekly | Orders arrive only on delivery days |

**The comparison: an owner ordering by feel.** On each delivery day the owner orders yesterday's sales × days until the next delivery, plus 10% "to be safe". They only half allow for stock already on the shelf. This is our model of ordering from a notebook (4 of 5 owners we interviewed use one); it is not measured.

We also ran two simple forecasts as checks: "same as yesterday" and the 7-day average.

**Measures**
- **Waste %**: units that expired ÷ units demanded.
- **Waste value (₦) and weight (kg)**.
- **Stockout days**: product-days when demand was higher than stock.
- **Lost sales**: units customers wanted but could not buy.
- **WAPE**: total forecast error ÷ total demand. Lower is better.

### Main result (average of 5 datasets, per 28 days, all 5 products)

| | Owner by feel | ShelfSense v1.2 | Change |
|---|---:|---:|---:|
| Waste, % of demand | 8.7% | **1.5%** | −7.2 pts |
| Waste value | ₦165,220 | **₦26,440** | −₦138,780 (−84%) |
| Waste weight | 60.4 kg | **10.4 kg** | −50 kg (−83%) |
| Stockout days | 15.4 | **6.4** | −58% |
| Lost sales | 94.4 units | **29.2 units** | −69% |
| WAPE | 42.1% | **29.9%** | −12.2 pts |

ShelfSense cuts waste **and** empty shelves at the same time. A tool that simply ordered less would cut waste but empty more shelves.

The **8.7%** owner waste rate is the baseline the app's Impact tab compares against. It is stored in `results/impact_baseline.csv` and marked synthetic.

### How we chose the rules

We tested each candidate rule on the same 5 datasets (`results/rule_choice_5_seeds.csv`):

| Rule | Waste % | Stockout days | Lost sales |
|---|---:|---:|---:|
| Owner by feel | 8.7 | 15.4 | 94.4 |
| 10% on shortfall, 2-day cover, no order on Discount/Move cards (first version) | 0.0 | **50.2** | 401.8 |
| 10% on shortfall, cover to next delivery, no order on Discount/Move | 0.3 | 12.0 | 83.4 |
| 10% on demand, cover to next delivery, order on every card | 0.7 | 9.2 | 46.6 |
| **20% on demand, cover to next delivery, order on every card (v1.2, chosen)** | **1.5** | **6.4** | **29.2** |
| 30% on demand, cover to next delivery, order on every card | 2.9 | 5.0 | 22.8 |

What we learned:
- **The first version looked perfect on waste and failed the owner.** It had zero waste but 50 empty-shelf days out of 140 product-days, because stock ran out before the next delivery. Waste alone is the wrong measure.
- **Cover must run until the next delivery.** Yoghurt and eggs arrive weekly, so a 2-day cover cannot last until the next truck.
- **Show the order on every card.** A Discount or Move card used to hide the order, so the shop ran dry the day after a discount.
- **We chose a 20% buffer.** Going from 20% to 30% saves 1.4 stockout days but nearly doubles waste. 20% is the balance point. A shop owner can change it later.

### Sensitivity to deliveries (seed 1)

| Scenario | Waste % | Stockout days |
|---|---:|---:|
| ShelfSense, cover to next delivery (chosen) | 2.8 | 8 |
| ShelfSense, fixed 2-day cover | 0.3 | 46 |
| ShelfSense, if every product could be restocked daily | 0.3 | 1 |
| Owner by feel | 11.6 | 19 |

The delivery schedule drives the result more than the forecast does. If a supplier delivered daily, waste and stockouts would both fall almost to zero. We will share this with pilot owners when they choose suppliers.

### Rule tests

`src/test_rules.py` checks 6 cards with known answers: one each for Discount, Move, Order and Hold, plus pack rounding and the 500 cap. One example: yoghurt with 40 on hand and 1 day to expiry gives **Discount 20%, order 84** (7 packs of 12). The app's backend tests use the same v1.2 rules and include this exact case (`app/backend/tests/test_domain.py`, `test_v12_yoghurt_card_discounts_and_orders_84_for_one_day_stock`).

### Limits of the backtest

- **The data is synthetic.** It is shaped by what owners told us, but it is not their sales. Real demand may be noisier, for example with holidays, rain or a competitor opening.
- The "owner by feel" behaviour is our model of the owners we interviewed. Some owners are better than this.
- It covers 5 products and one shop type.
- It assumes owners follow every card. In real use some cards will be edited or rejected, and the app records those decisions so this can be measured in the pilot.

**Next step:** a 4-week pilot with 2–3 real shops, comparing waste and stockouts with the 2 weeks before they started.

---

## 2. Usability test: can an owner use it?

**Method:** 3 testers who had not seen the app tested it remotely on 28 Nov 2026 (codes T1–T3). Two described themselves as shop owners or shop workers. Each used the demo account to do the morning check: a stock count for 5 products, a decision on each card, then the Impact tab. Afterwards each completed the 10-question System Usability Scale (SUS) and gave consent through the tester notice.

| Tester | Role | Device | Morning check time (self-reported) | Finished without help | SUS |
|---|---|---|---:|---|---:|
| T1 | Shop owner or worker | Android phone | 168 s | Yes | 77.5 |
| T2 | Shop owner or worker | Laptop | 90 s | Yes | 87.5 |
| T3 | Other | Laptop | 30 s | Yes | 75.0 |
| **Average** | | | **96 s** | **3 of 3** | **80.0** |

A SUS score of 68 is average and 80 or above is good, so 80.0 meets our PRD target of 70. All three testers finished without help, on average within our 2-minute target. Times were reported by the testers; 30 s looks low for five products, so we treat the times as rough.

**What testers said:** none of the three reported a confusing part or a change they would make ("Nothing", "Nothing yet").

**Limits:** three testers is a small sample, and the other three tester slots (T4–T6) were not filled before the deadline. The scores are encouraging, not proof; the pilot will test usability with more owners over several weeks, including timed checks on a phone.

---

## 3. AI evaluation: can the card reason be trusted? (Seuna)

**Job:** write a one-line, plain-English reason for each card. The AI never chooses the action or the number; the rules do.

### Choosing the model

On 23 Nov 2026 the two Meta models in our first plan returned `HTTP 410 Gone`: they had been retired from NVIDIA's hosted catalog. Because model names come from environment settings, switching was a one-line change. We then compared NVIDIA's two active instruct models on the same 30 fixed cards (25 cards covering 5 products × 4 actions, plus 5 edge cases). The cards were frozen before any prompt tuning.

| Measure (30 cards, live, 23 Nov) | `nemotron-3.5-lightning-30b-a3b` (chosen) | `nemotron-3.5-bolt-e4b` |
|---|---:|---:|
| Valid replies before the checks | 29 / 30 | 30 / 30 |
| Edge cases passed | 5 / 5 | 5 / 5 |
| Invented numbers caught by the checks | 1 (card C09) | 0 |
| **Invented numbers or products shown to an owner** | **0** | **0** |
| Shown reasons within format (≤ 40 words, 1–2 sentences) | 30 / 30 | 30 / 30 |
| Timeouts or HTTP errors | 0 | 0 |
| Median response time | 1.22 s | 1.37 s |
| 95th percentile response time | **1.55 s** | 1.72 s |

**Why Lightning, although Bolt passed every check:** reading the sentences showed Bolt misusing numbers. For card C01 (order 24 loaves, forecast 18, 16 on hand, 3 days to expiry), Lightning wrote *"Order 24 loaves of Agege bread to meet 18-unit forecast demand with 16 on hand and 3 days to expiry."* Bolt wrote *"ORDER Agege bread 18 loaves to meet demand."* That passed the number check, because 18 is on the card, but it states the forecast as the order quantity. Lightning was also faster at both the median and the 95th percentile.

### The failed case, and how the checks catch errors

Every reason is checked before display. If a check fails, or NVIDIA is slow (over 8 s) or returns an error, the card shows a rule template instead.

| Failure | Example | What the owner sees |
|---|---|---|
| **Arithmetic the model added (live, card C09)** | Tomatoes, Hold, 20 on hand, forecast 9: the model wrote "about 2 days of cover". 2 is not on the card | Blocked; template: *"20 units cover forecast demand before expiry; keep the current stock."* |
| Invented number | "...so order **45** loaves" | Template |
| Hidden rule value | "...with a **10%** buffer" | Template |
| Another product named | "Agege bread and **milk** are low..." | Template |
| Too long | 3 sentences or over 40 words | Template |
| Retired model, timeout, rate limit | `HTTP 410`, over 8 s, `HTTP 429` | Template, and the error is logged |

The checks are in `app/backend/app/nvidia.py` (`validate_card_reason`), with tests in `app/backend/tests/test_nvidia_reasons.py`.

### Privacy and limits

- Requests to NVIDIA contain only the product name, unit, action and the card's numbers. They never contain a shop ID, email or user code.
- Daily caps are set in the code: 100 calls per owner, 20 per demo session and 300 in total (`app/backend/app/config.py`). Our security owner has not yet verified them on the live app; see [`docs/SECURITY.md`](docs/SECURITY.md).
- **Label photos (F3) are left out of this release.** NVIDIA's trial endpoints log inputs, and a photo taken in a shop could capture people or other personal details. A later release would need an endpoint that keeps no data.

## Reproduce the backtest

```bash
cd analysis
pip install -r requirements.txt
python src/generate_data.py     # writes the synthetic data
python src/forecast.py          # writes results/*.csv
python src/test_rules.py        # 6 rule cases
```
