# ShelfSense: written summary

**Team:** Moses Okunlola (lead, cloud data analytics) · Kiaron Govender (cloud engineering) · Djenabou "Charifa" Alioum (cybersecurity) · Seuna Berners-Lee Christina (AI / NVIDIA)
**Programme:** Mentor Me Collective, Google Cloud Launchpad BUILD capstone, 2026 · **SDG:** 12.3 · **Live app:** https://shelfsenseapp.vercel.app

## 1. Research

Small grocery owners order bread, milk, eggs, tomatoes and yoghurt from a notebook and memory. Over-ordering means stock expires; under-ordering means customers leave without buying. SDG 12.3 asks for retail and consumer food waste per person to be halved by 2030, yet small shops have no forecasting tools.

We interviewed 5 owners in Buea (2), Lagos (2) and Besançon (1) on 13–15 Nov 2026. All 5 named waste, or getting quantities wrong, as their biggest problem. 4 of 5 use a notebook. One owner had stopped ordering items that were often wasted, then ran out when customers asked for them. 3 of 5 would act on advice only if they could change it. All 5 would note yesterday's waste if it were quick, and all 5 prefer WhatsApp.

These findings set our design rules: the owner always decides, waste and stockouts are balanced, the daily check takes under two minutes, and the app works offline. Five interviews is a small sample, so we treat them as signals.

## 2. Solution

Each morning the owner counts five products and picks the nearest expiry date. For each product ShelfSense shows one action card: **Order**, **Move to front**, **Discount 20%** or **Hold**, with an order quantity and a one-line reason. The owner approves, edits or rejects the card, and the next day's count shows whether it was right.

The forecast blends the same weekday over the last four weeks with the last seven days. Expected waste is stock on hand minus forecast times the days the stock can still be sold. The order covers demand until the next delivery plus 20%, rounded to whole packs. NVIDIA's Nemotron model writes the reason in plain words; it may only use numbers already on the card, and a rule template replaces it if a check fails.

**Architecture.** An Expo app (Android, iOS, web, offline sync) calls a FastAPI backend on **Cloud Run**, which stores data in **Firestore**. Every night **Cloud Scheduler** starts a **Cloud Run Job** that scores yesterday's cards and writes `daily_kpis` to **BigQuery** for the Impact tab. The NVIDIA key sits in **Secret Manager**, and **Terraform** creates the whole setup.

## 3. Testing

| Test | Method | Result |
|---|---|---|
| Backtest | 140 days of synthetic sales per product, matched to real shelf lives, prices, pack sizes and delivery schedules; last 28 days replayed; 5 datasets averaged | Waste 8.7% → **1.5%** of demand; waste value ₦165,220 → **₦26,440** per 28 days (−84%); empty-shelf days 15.4 → **6.4**; forecast error (WAPE) 42.1% → 29.9% |
| Rule choice | 6 rule variants on the same data | The first version had 0% waste but 50 empty-shelf days, so we rejected it. A 20% buffer balanced waste and stockouts. |
| Rule unit tests | 6 cards with known answers | All 6 pass in the analysis; the app's 98 backend tests include the same v1.2 cases |
| AI output | 30 test cards through Nemotron | 29 valid, **0 invented numbers**, 95% within 1.55 s |
| Usability | 3 testers new to the app (2 shop owners or workers), remote, System Usability Scale | **SUS 80.0** (77.5, 87.5, 75.0); all 3 finished without help |
| Security | Live-app tests (24, 26 Nov); secret scanning; service account review | Unlisted sign-in refused (403); tracking and photo routes removed; Cloud Run on its own account. Demo-separation and sign-out retests pending (`docs/SECURITY.md`) |
| Live app | Full runs of the demo on desktop and mobile, 23, 26 and 28 Nov | 17 issues logged; app-side fixes live by 28 Nov; backend rule fixes in the release code, not yet deployed (see README limits) |

## 4. Implementation plan and timeline

| Phase | When | What | Success measure |
|---|---|---|---|
| Build | 31 Oct – 28 Nov 2026 | Research, rules, app, cloud, AI, security, evaluation | Working demo; all tests above |
| Pilot | Jan – Feb 2027 | 2–3 interviewed shops (3 offered), 4 weeks each; the first 2 weeks record waste with the usual ordering as a baseline | Waste below baseline; empty-shelf days not higher; ≥ 70% of cards decided |
| Fit to the shop | Mar 2027 | Shelf lives per shop; return-to-supplier and donate actions | Fewer edited cards |
| WhatsApp | Q2 2027 | Morning cards sent on WhatsApp | Daily use without opening the app |
| More products | Q3 2027 | Owners add their own products | 20+ products per shop |

## 5. Resources

| Resource | Detail | Cost |
|---|---|---|
| People | 4 members across data analytics, cloud engineering, cybersecurity and AI | Volunteer time |
| Google Cloud | Cloud Run, Cloud Run Job, Cloud Scheduler, Firestore, BigQuery, Secret Manager | Within free tiers; $5 billing alert |
| NVIDIA | API catalog trial, Nemotron models | Free trial, capped at 300 calls a day |
| Hosting and tools | Vercel (web app), GitHub with gitleaks CI, Expo | Free plans |

## 6. Risks

| Risk | How we handle it |
|---|---|
| Results are synthetic and may not hold in real shops | The pilot measures each shop against its own 2-week baseline |
| Owners skip the daily check | It takes under 2 minutes, works offline, and will move to WhatsApp |
| The AI invents a number | Every reason is checked against the card; it falls back to a template |
| The NVIDIA trial ends or slows | Template fallback and usage caps; the rules work without the AI |
| Shop data is exposed | Allow-list sign-in, least-privilege service accounts, secrets in Secret Manager, deletion within 7 days |
| Cloud costs grow | One warm instance only during review, then scale to zero; $5 alert |

## 7. Next steps

Recruit the three owners who offered to test, and agree the pilot start date. Set shelf lives per shop, starting with milk at 5 days as owners reported. Then build WhatsApp delivery of the morning cards.
