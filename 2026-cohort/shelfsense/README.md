# ShelfSense

**ShelfSense tells a small-shop owner what to order, move, discount or hold each morning, so perishables sell before they expire.**

Mentor Me Collective · Google Cloud Launchpad BUILD capstone · 2026 cohort · UN SDG 12.3

| | |
|---|---|
| Live app | https://shelfsenseapp.vercel.app (tap **Try Demo Account**) |
| Presentation (8 slides) | [Google Slides](https://docs.google.com/presentation/d/1xhPndiyDv46-c4e2EBTbeQ33KLCv2f9I3nn1_FwZH5k/view) · PDF: [`docs/ShelfSense_Deck.pdf`](docs/ShelfSense_Deck.pdf) |
| Walkthrough video (4:48) | [Watch on Google Drive](https://drive.google.com/file/d/1PvpIOjnuWEjofUAcN59XgZRGeq4J5YmC/view) · copy in repo: [`docs/video/ShelfSense_walkthrough.mp4`](docs/video/ShelfSense_walkthrough.mp4) |
| Written summary (3 pages) | [`SUMMARY.md`](SUMMARY.md) |
| Evaluation | [`evaluation.md`](evaluation.md) |

All results below come from **synthetic data** built to match the shops we interviewed. The demo account runs on the same synthetic data and is labelled as such. We have not yet run a pilot with real shops.

---

## Who it is for

ShelfSense is for owners of small grocery shops and market stalls who sell perishables (bread, milk, eggs, tomatoes, yoghurt) and decide orders from a notebook. Our first persona is a shop owner in Lagos with one or two staff, a phone, and patchy internet.

## The problem

Small shops order perishables by feel. Too much, and the extra expires; too little, and customers leave without buying. Supermarkets have forecasting software; small shops have a notebook. Food wasted at retail is the target of **SDG 12.3**: halve food waste per person at retail and consumer level by 2030.

We interviewed 5 shop owners in Buea, Lagos and Besançon on 13–15 Nov 2026:
- All 5 named waste, or getting quantities wrong, as their biggest problem.
- 4 of 5 track stock in a notebook. The fifth uses shop software that doesn't track expiry or predict demand.
- One owner stopped ordering items that kept being wasted, then ran out when customers asked for them. Cutting waste on its own causes stockouts.
- 3 of 5 would follow advice like "order 12 loaves" only if they could change it.
- All 5 would rather get messages on WhatsApp than in a new app.

Full notes: [`docs/research/feedback-log.md`](docs/research/feedback-log.md)

## What ShelfSense does

Each morning, in about two minutes:

1. **Stock check.** The owner counts what is on the shelf and picks the nearest expiry date for 5 products.
2. **Action card.** For each product, ShelfSense shows one action, an order quantity, and a one-line reason.
3. **The owner decides.** Approve, edit or reject. The owner always has the final say.
4. **Outcome check.** The next day's stock check shows whether yesterday's card was right; a nightly job scores it.

### The rules (v1.2)

| Step | Rule |
|---|---|
| Forecast | 50% the average of the same weekday over the last 4 weeks + 50% the average of the last 7 days. New products start from a profile. |
| Expected waste | Stock on hand − forecast × days the stock can still be sold |
| **Discount 20%** | Waste expected and stock expires within 1 day |
| **Move to front** | Waste expected |
| **Order** | Stock won't last until the next delivery |
| **Hold** | Otherwise |
| Order quantity | Enough to last until the next delivery + 20%, minus stock on hand, rounded up to whole packs, capped at 500. Shown on every card. |

We kept the rules simple enough for an owner to check. The AI explains each card; it never changes the action or the number.

## Results

We replayed 28 days for all 5 products and compared an owner ordering by feel with ShelfSense. We averaged the results over 5 synthetic datasets.

| Per 28 days | Owner by feel | ShelfSense | Change |
|---|---:|---:|---:|
| Waste, % of demand | 8.7% | **1.5%** | −7.2 pts |
| Waste value | ₦165,220 | **₦26,440** | −84% |
| Waste weight | 60.4 kg | **10.4 kg** | −83% |
| Days with an empty shelf | 15.4 | **6.4** | −58% |
| Sales lost to empty shelves | 94.4 units | **29.2 units** | −69% |
| Forecast error (WAPE) | 42.1% | **29.9%** | −12.2 pts |

ShelfSense cuts waste and empty shelves at the same time. Our first rule set reached zero waste but left a shelf empty on 50 of 140 product-days, so we rejected it.

The Impact tab converts kilograms saved into meals and CO₂ using published averages: 1 kg ≈ 2.4 meals ([WRAP, 420 g per meal](https://wrap.ngo/system/files/2020-09/WRAP-Expressing%20redistributed%20food%20surplus%20as%20meal%20equivalents%20%28WRAP%20guidance%29.pdf)) ≈ 2.5 kg CO₂e ([FAO Food Wastage Footprint, 2013](https://fao.org/4/i3347e/i3347e.pdf)). These are estimates, not measured in the shop.

**Usability:** 3 testers new to the app (2 of them shop owners or workers) scored it **80 on the System Usability Scale** (68 is average), and all three finished the morning check without help. A small sample; see [`evaluation.md`](evaluation.md).

Method, rule comparison and usability results: [`evaluation.md`](evaluation.md)

## Screenshots

From the live demo (synthetic data):

| Stock check | Action card | Impact |
|---|---|---|
| ![Morning stock check with the synthetic-data label](docs/screenshots/stock-check.jpg) | ![Action card: 20% off yoghurt, 40 cups on hand, 1 day to expiry](docs/screenshots/action-card.jpg) | ![Impact page: waste and money saved against the baseline](docs/screenshots/impact.jpg) |

## How it is built

```
Owner's phone: Expo app (Android, iOS, web), works offline and syncs later
        │
        ▼
Cloud Run: FastAPI ──────────────► Firestore: shops, stock checks, cards, decisions
        │                                   │
        │ card reason                       │ every night at 22:00 Lagos time
        ▼                                   ▼
NVIDIA API: Nemotron        Cloud Scheduler → Cloud Run Job → BigQuery: daily_kpis → Impact tab
(key in Secret Manager)
```

### Google Cloud

| Service | What it does in ShelfSense |
|---|---|
| **Cloud Run** | Hosts the FastAPI backend: stock checks, card generation, decisions, metrics |
| **Cloud Run Job + Cloud Scheduler** | Runs nightly at 22:00 Lagos time: copies the day's data to BigQuery, scores yesterday's cards, writes `daily_kpis`. Safe to rerun. |
| **Firestore** | Stores shops, products, stock checks, cards and decisions |
| **BigQuery** | Holds the nightly copy and the `daily_kpis` table behind the Impact tab |
| **Secret Manager** | Holds the NVIDIA API key, which Cloud Run reads as `NVIDIA_API_KEY`; the key is never in code or chat |
| **Terraform** | Creates all of the above (`app/infra/terraform`) |

A $5 billing alert guards the budget. Cloud Run keeps one warm instance during the review period so the demo opens quickly, then goes back to scaling to zero.

### NVIDIA

| Item | Detail |
|---|---|
| Model | `nvidia/nemotron-3.5-lightning-30b-a3b` via the NVIDIA API catalog; `nemotron-3.5-bolt-e4b` tested for comparison |
| Job | Writes the one-line reason on each card in plain words |
| Guardrails | Each reason may only use numbers already on the card and must name the card's product. If a check fails or the API is slow, the card shows a rule template, and the card says which one it is. |
| Limits (designed) | 100 calls per owner per day, 20 per demo session, 300 per day in total. Verification status: [`docs/SECURITY.md`](docs/SECURITY.md) |
| Result | On 30 test cards: 29 reasons valid, 0 invented numbers, 95% within 1.55 s |

## Run it yourself

**App and API** (`app/`):

The quickest way runs the app with its built-in synthetic demo, with no backend needed:

```bash
cd app
npm install
cp .env.example .env          # keeps EXPO_PUBLIC_API_MODE=mock
npx expo start                # press w for web, then tap "Try Demo Account"
```

For the full stack (FastAPI backend with Firestore, Pub/Sub and Cloud Storage emulators), run `docker compose up -d` in `app/` and set `EXPO_PUBLIC_API_MODE=live` and `EXPO_PUBLIC_API_BASE_URL=http://localhost:8000` in `.env`. Backend tests: `cd app/backend && pip install -r requirements.txt && python -m pytest tests -q`. Cloud deployment: [`app/infra/terraform/README.md`](app/infra/terraform/README.md). Full instructions: [`app/README.md`](app/README.md).

**Backtest** (`analysis/`):

```bash
cd analysis
pip install -r requirements.txt
python src/generate_data.py   # writes the synthetic data
python src/forecast.py        # writes results/*.csv
python src/test_rules.py      # 6 rule cases
```

## Privacy and security

- We collect only what the cards need: stock counts, expiry dates and decisions. No data about shoppers is stored. Owner emails are kept only on the pilot allow-list for sign-in.
- Sign-in is with Google, limited to shops on the allow-list. Everyone else uses the demo account.
- The Cloud Run service runs under its own service account, with no user-managed keys.
- Secret scanning (gitleaks) runs on every push and pull request in both repositories.
- There are no label photos in this release: no photo screens, and the storage bucket is empty and not public.
- Data is deleted within 7 days of a request to shelfsense26@gmail.com and is kept no later than 31 Dec 2026.
- The consent text names NVIDIA's API Trial Terms, because card details are sent to NVIDIA to write the reason.

Our security owner tested the live app on 24 and 26 November. [`docs/SECURITY.md`](docs/SECURITY.md) lists each control as **Verified** or **Not verified**, with the findings and their fixes.

## Limits

- The results come from synthetic data. They show the rules work as designed, not what a real shop will save.
- 5 products and one shop type.
- Owners asked for WhatsApp; this release is an app.
- Several security controls are built but not yet independently verified (usage caps, audit log, shop isolation between two owners); see [`docs/SECURITY.md`](docs/SECURITY.md).
- **The live demo runs an earlier backend than the release code.** The fixes made on 27 Nov (order cover by delivery day, pack rounding, profile fallbacks for products with no sales, demo reset) are in the code at `v1.0-capstone`, with tests, but had not been deployed to Cloud Run by the deadline. On the live demo, orders can therefore cover too many days (for example, bread), and demo visitors share one demo shop.
- **AI reasons on the live demo:** the NVIDIA key was not connected to the live service before the deadline, so the live demo shows the rule-template reasons. The AI results above come from the live model evaluation on 23 Nov.
- **Sign-out on a shared phone:** a fix showing the Google account chooser after sign-out is in the code; it had not been retested on the live app by the deadline.

## Future ideas

- **Cards on WhatsApp**, the channel all 5 owners prefer.
- **Shelf lives per shop.** Owners told us milk lasts about 5 days, not 7, and tomatoes 2–4 days in Buea.
- **Return-to-supplier and donate actions.** Owners already do both.
- **Learn from edits.** When an owner keeps changing a card, adjust that product's buffer.
- **Work alongside existing shop software**, for owners who already use a till system.
- **A real pilot dataset** to replace the synthetic backtest.

## Folder layout

| Folder | Contents |
|---|---|
| `app/` | Expo app, FastAPI backend, Terraform, CI (tag `v1.0-capstone`) |
| `analysis/` | Synthetic data generator, forecast and backtest, rule tests, results |
| `docs/` | PRD, interview log, security notes, screenshots, deck PDF, walkthrough video |

## Team

| Name | Track | Contribution |
|---|---|---|
| Moses Okunlola (lead) | Cloud data analytics | Interviews in Lagos and Besançon; v1.2 rules; synthetic data and backtest; KPIs and Impact baseline; PRD; usability test; evaluation; documentation |
| Kiaron Govender | Cloud engineering | Expo app; FastAPI on Cloud Run; Firestore; Terraform; CI; nightly job; deployment |
| Djenabou "Charifa" Alioum | Cybersecurity | Sign-in allow-list; secret handling; least-privilege roles; privacy and consent texts; security tests; secret scanning in CI |
| Seuna Berners-Lee Christina | AI / NVIDIA | Interviews in Buea; Nemotron card reasons; output checks; usage caps; fallback; AI evaluation |

Detail and links to each person's work: [`CONTRIBUTIONS.md`](CONTRIBUTIONS.md)

License: MIT ([`LICENSE`](LICENSE))
