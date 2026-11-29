# **ShelfSense — Product Requirements Document (PRD)**

Nov 3, 2026 

## **Overview**

**This PRD turns the ShelfSense product brief into buildable requirements: what each feature must do, how we know it works, and who builds it.** The brief explains *why* (persona, problem, SDG 12.3); this document explains *what exactly*; the Beginner Build Guide explains *how*.

**Product:** ShelfSense, an Expo app (Android, iOS and web, with layouts that adapt to phone and desktop) that gives a small shop owner one action card per perishable product each morning (order / hold / discount / move to front), explains why, records the owner's decision and checks the next day whether it was right. It works offline and syncs when the connection returns.

**Status:** v1.2, Nov 16, 2026 · **Owner:** Moses (Team Lead) · **Reviewers:** Kiaron, Djenabou, Seuna · Changes after Nov 6 are logged in the change log at the bottom of this section.

### **Goals**

1. Reduce perishable food waste in a small shop by at least 20% versus ordering by feel, without more stockouts (shown by backtest, then by pilot data).  
2. Make the daily decision take under 2 minutes on a phone, designed for the owner standing at the shelf, not an analyst at a desk (agreed at the kickoff sync, Nov 3).  
3. Give advice the owner understands and controls: every card has a reason and can be overruled.  
4. Prove both Google Cloud and NVIDIA power real features, as BUILD requires.

### **Non-goals (for this version)**

Supplier ordering, payments or POS integration, more than 5 products, multiple shops per account, languages other than English, exact discount pricing, storing customer data. See the brief's out-of-scope list.

### **Priority labels used in this PRD**

* **Must:** required for the Nov 6 hackathon MVP or the final submission; without it we fail a rubric line  
* **Should:** planned for Weeks 2–3; strengthens the score  
* **Could:** only if time allows

### **Change log**

| Date | Change | By |
| :---- | :---- | :---- |
| Nov 3 | First draft | Moses |
| Nov 16 | v1.2. Platform updated to the Expo app and FastAPI backend (native, web, offline). Business rules aligned with the backend code and the backtest: action cards use expected waste; 20% order buffer on demand; orders cover the days until the next delivery and show on every card; outcome scored against expected waste; Impact baseline set from the backtest and labelled synthetic. Open questions 2 and 3 answered, question 9 added. F4 co-owned by Moses and Seuna. Markdown copy in the repo at docs/PRD.md. Acceptance criteria verified in Kiaron's local build (code and tests) marked ☑ and "(done, local build)"; Release 1 closed. | Moses |
| Nov 16 | Security and privacy review: F1 and F11 criteria, data rules, security and privacy requirements, open question 7 | Djenabou |
| Nov 21 | Privacy decisions (Djenabou's six points): contact shelfsense26@gmail.com; deletion requests handled within 7 days; real owner data kept until the pilot ends, 31 Dec 2026 at the latest; owner emails kept only on the pilot list for sign-in (Kiaron to confirm); no label photos in the demo; NVIDIA caps 20 calls per demo session per day and 300 per day in total (pending Seuna's key limits); results reported only as totals, no owner named; Seuna to check the NVIDIA API trial terms. Open questions 1, 6 and 8 answered and 9 partly answered from the 5 interviews (docs/research/feedback-log.md). 23 Nov: NVIDIA models changed to Nemotron 3.5 (Llama retired); F6 evaluation added (29/30 valid, 0 invented numbers); label photos (F3) out of this release; consent text names NVIDIA's API Trial Terms (inputs logged to operate and improve the service; no personal data sent); NVIDIA key stored only in Secret Manager. 24 Nov: F1 sign-in and sign-out criteria marked as failing on the live app (Djenabou's security tests A1 and A5); typo fixed in Analytics. 26 Nov: aligned with the final privacy notice (Djenabou's PRD check): label-photo leftovers removed from Data requirements and Analytics; real-shop rows kept until 31 Dec 2026 at the latest; shopper and owner data wording, 7-day deletion and totals-only reporting added to the Privacy row; open question 7 closed; F1 allow-list passes on retest (A1), sign-out still fails (A5), demo-reset criterion added (B2); F3 marked as a later release; old struck-through text removed. | Moses |

## **Users and roles**

**Three kinds of people use ShelfSense, and each sees only what they need.**

| Role | Who | How they get in | What they can do | What they cannot do |
| :---- | :---- | :---- | :---- | :---- |
| **Shop owner** | Pilot owners (persona: Funmi) | Google sign-in; email must be on the allow-list | Stock check, see and decide on cards, outcome check, see their own Impact page | See any other shop's data |
| **Demo visitor** | Judges, review agent, testers, anyone with the link | "Try Demo Account" on the welcome screen | Use the full loop on synthetic data; see the Impact page | Write to real shops; see real owner data |
| **Team admin** | The 4 team members | Google Cloud console (IAM) | Deploy, view logs, manage the allow-list and secrets | Read owners' raw data except for agreed debugging |

**One shop per owner** in this version. The shop is identified by an internal shop\_id. The owner’s email is not stored in the app’s data; the owner’s email is kept only on the pilot list (allow-list) so the owner can sign in, and is not attached to shop data (decided 21 Nov; Kiaron to confirm this matches the deployed version).

## **Feature list**

**Eleven features; seven are Must for the Nov 6 MVP, the rest arrive in Weeks 2–3.**

| ID | Feature | Priority | Owner | Uses | Target |
| :---- | :---- | :---- | :---- | :---- | :---- |
| F1 | Access: demo shop \+ Google sign-in with allow-list | Must | Djenabou \+ Kiaron | Google OAuth | Demo: Nov 6 · Sign-in: Nov 7 |
| F2 | Morning stock check (count \+ expiry for 5 products) | Must | Kiaron | Expo, FastAPI, Firestore | Nov 5 |
| F3 | Expiry date from label photo | Should | Seuna | NVIDIA vision | Not in this release (Future Idea) |
| F4 | Demand forecast \+ two baselines | Must | Moses \+ Seuna | Python, BigQuery | Nov 5 |
| F5 | Action cards (order / hold / discount / move to front) | Must | Moses \+ Kiaron | Python | Nov 5 |
| F6 | Plain-language reason on each card | Must | Seuna | NVIDIA text | Nov 6 |
| F7 | Approve / Edit / Reject with decision log | Must | Kiaron | Firestore | Nov 6 |
| F8 | Next-day outcome check and card scoring | Should | Kiaron \+ Moses | Firestore | Nov 14 |
| F9 | Impact page (KPIs vs baseline) | Must (final) | Moses | BigQuery | Nov 18 |
| F10 | Nightly job (sync, score, refresh forecasts) | Should | Kiaron | Cloud Run Jobs, Scheduler | Nov 18 |
| F11 | Usage caps and audit log | Must (final) | Djenabou | Firestore | Nov 13 |
| — | Hosting on a public link | Must | Kiaron | Cloud Run, Secret Manager | Nov 6 |

## **Functional requirements**

**Each feature has a user story and acceptance criteria; a feature is "done" only when every criterion passes and is shown in a test or the demo.**

### **F1 — Access**

*As a judge, I want to open the app without an account, so I can see the full product. As an owner, I want only me to see my shop's data.*

* ☑ The welcome screen offers "Try Demo Account" and "Sign in". (done, local build)  
* ☑ The demo account works fully on synthetic data and never writes to real shops. (done, local build)  
* ☐ Each demo visit starts from fresh synthetic data, so visitors never see each other's entries. (Fails on the live app, 26 Nov: visitors share one demo shop, security test B2)  
* ☑ Sign-in requires Google; an email not on the allow-list sees "not on the pilot list" and no data. (done, local build; passes on the live app, 26 Nov retest: an unlisted address is refused with a 403 in two browsers, security test A1)  
* ☐ Sign-out works; the session expires after 30 days at most. (done, local build; fails on the live app, 24 Nov: after sign-out, the next sign-in reopens the same account without the account chooser, security test A5)

* ☐ The server takes the shop from the verified sign-in token and never from the request; an owner who asks for another shop's data is refused, tested with two owner accounts

* ☐ Every request is checked on the server (token signature, expiry, audience, then allow-list); removing an email from the allow-list blocks that owner's next request.

* ☐ First sign-in shows the privacy notice and asks the owner to accept before any data is saved; the notice version and time are logged without the email

* ☐ Demo and tester screens show the short tester notice. Text for both notices is in the privacy and consent draft

### **F2 — Morning stock check**

*As an owner, I want to record what's on my shelf in under a minute, so the app knows my stock.*

* ☑ One form shows all 5 products, each with quantity (whole number 0–500) and earliest expiry date. (done, local build)  
* ☑ Expiry date cannot be more than 60 days ahead or in the past; invalid input shows a clear message and nothing is saved. (done, local build)  
* ☑ Submitting saves one stock-check record per product with date and shop. (done, local build)  
* ☑ A second check on the same day replaces the first, and repeating a submission after reconnecting never creates duplicates. The check works offline: it is queued and synced when the connection returns, with a visible sync indicator. (done, local build)

### **F3 — Expiry date from a label photo**

*As an owner, I want to snap the label instead of typing the date. Not in this release (decided 23 Nov): kept as a Future Idea, so no photos are collected or stored. The criteria below are kept for a later release and are not release criteria for this one.*

* ☐ Each product has a "Snap label" option that accepts a JPG/PNG up to 5 MB.  
* ☐ A readable date fills the date field for the owner to confirm or correct; the owner always confirms.  
* ☐ If the model returns no date or low confidence, the app says "Couldn't read the date, please type it".  
* ☐ The photo is processed in memory and not stored.

> **SEUNA : Reviewed ✅** 

### **F4 — Forecast**

*As an owner, I want ShelfSense to know how much I'll likely sell tomorrow.*

* ☐ For each product, the app computes tomorrow's forecast using the ShelfSense method and both baselines (rules in Business rules).  
* ☑ With less than 4 weeks of history it uses whatever same-weekday and 7-day history exists. With none, it uses the product's typical demand × weekday factor, and the card says the forecast is based on a profile, not history. (done, local build)  
* ☑ Forecasts are reproducible: the same history always gives the same number. (done, local build)

**SEUNA : Quick role-alignment check:** My Mentor Me Collective role brief for the AI Research Foundations lane specifically asks me to *"compare a naive demand guess with one statistical method and report which wins"*, evaluate waste reduction, and verify honest `synthetic` mode labeling.Can we put **Moses \+ Seuna** on F4 / backtest evaluation so I co-own the baseline comparison in `docs/evaluation.md`? 

### **F5 — Action cards**

*As an owner, I want one clear instruction per product each morning.*

* ☑ After the stock check, exactly one card per product appears with: action, order quantity (if any), forecast, on-hand, days to expiry, expected waste if nothing is done. (done, local build)  
* ☐ Actions follow the Business rules exactly, in the backend and in the demo account (one rule set, covered by automated tests).  
* ☐ Order quantity is never negative, never above 500, and a whole number of supplier packs. It is shown on every card where it is above 0, including Discount and Move-to-front cards.

### **F6 — Plain-language reason**

*As an owner, I want to know why ShelfSense suggests something, so I can trust or overrule it.*

* ☐ Each card shows one or two sentences, in plain English, using only the card's numbers.  
* ☐ The reason never contains a product or number not on the card (checked in AI evaluation).  
* ☐ If NVIDIA fails or takes over 8 seconds, a template reason shows instead (e.g. "Forecast 14, on hand 2, so order 12").

> **SEUNA : Reviewed ✅** 

### **F7 — Decide and log**

*As an owner, I want to approve, change or reject each card.*

* ☑ Each card has Approve, Edit (change the quantity or action) and Reject. (done, local build)  
* ☑ Every decision is saved with time, original card, final values and decision type; an audit-log entry is written too. (done, local build)  
* ☑ A decided card shows its status and can be changed again the same day (both versions logged). (done, local build)

### **F8 — Next-day outcome check**

*As an owner, I want ShelfSense to learn whether yesterday's advice worked.*

* ☑ The next morning's stock check also asks per product: units sold, units thrown away, and "Sold out yesterday? (yes/no)". (done, local build)  
* ☑ Yesterday's card is scored Right / Too much / Too little using the Business rules and the score is saved. (done, local build)  
* ☑ If no check is done for a day, that card stays unscored (not counted as right or wrong). (done, local build)

### **F9 — Impact page**

*As an owner or judge, I want to see whether ShelfSense is making a difference.*

* ☐ Shows waste, stockout days, money and kg saved versus the ordering-by-feel baseline (see Business rules), with a chart.  
* ☐ Shows card accuracy and approval rate over time once outcome data exists.  
* ☐ Every number states its data source and whether it is synthetic. In the demo account the page shows a visible "Demo data (synthetic)" label.

### **F10 — Nightly job**

* ☐ Runs every night at 22:00; copies the day's records to BigQuery, scores cards, writes one row of daily KPIs.  
* ☐ A failed run is visible in the logs and does not corrupt data; rerunning the same day is safe.

### **F11 — Usage caps and audit log**

* ☐ Each signed-in owner can make at most 100 NVIDIA calls per day; above that, template reasons and manual dates are used. (A day runs from 00:00 to 24:00 in UTC+1. Every attempt counts, including retries and timeout. Counters are updated in a single atomic step, so two simultaneous requests cannot both pass the cap)

* ☐ Signed-in owner: 100 NVIDIA calls per day.

* ☐ Each demo session can make at most 20 NVIDIA calls per day (per session and per IP address); label photos are off in the demo 

* ☐ All users together can make at most 300 NVIDIA calls per day (to be confirmed against the NVIDIA key's limits, Seuna); when it is reached, everyone gets template reasons and typed dates until the next day

* ☐ Sign-ins, refused sign-ins and every card decision are written to the audit log. The audit log also records consent given and withdrawn, data-deletion requests and their completion, daily-cap hits, and allow-list changes. For card decisions, the entry holds the original and final values, so a decision changed the same day shows both versions (F7).

## **Business rules**

**All numbers are calculated by these rules in code, never by the AI, so every card can be tested and explained.** Rule values (buffer, thresholds) live in one config file. The backend (backend/app/domain.py), the demo account and the backtest (src/forecast.py) all follow these rules.

### **Products (defaults, editable per shop)**

Weekday pattern: Saturday ×1.3, Friday ×1.15, Sunday ×0.8 (bread ×1.1), other days ×1.0. Pack sizes and delivery days are assumptions to check against the interviews (open question 9).

| Product | Unit | Typical weekday demand | Shelf life | Price (₦) | Pack size | Delivery every |
| :---- | :---- | :---- | :---- | :---- | :---- | :---- |
| Bread (Agege) | loaf | 18 | 4 days | 1,200 | 1 | 1 day |
| Tomatoes | kg | 9 | 6 days | 1,800 | 1 | 2 days |
| Fresh milk | 1 L carton | 10 | 7 days | 2,200 | 6 | 3 days |
| Yoghurt | cup | 14 | 10 days | 900 | 12 | 7 days |
| Eggs | crate of 30 | 3 | 21 days | 5,500 | 1 | 7 days |

### **Forecast**

| Method | Rule | Role |
| :---- | :---- | :---- |
| Naive baseline | Tomorrow \= units sold yesterday | Stand-in for "ordering by feel" |
| 7-day baseline | Tomorrow \= average of the last 7 days | Second, tougher baseline |
| ShelfSense | 50% × average of the same weekday over the last 4 weeks \+ 50% × 7-day average | The forecast shown on cards |

### **Action card (checked in this order; the first match wins)**

**Expected waste** \= units on hand − forecast × days the stock can still be sold (days to expiry \+ 1, capped at shelf life), never below 0\.

| \# | Condition | Action |
| :---- | :---- | :---- |
| 1 | Expected waste \> 0 and earliest expiry ≤ 1 day away | **Discount (20%)** |
| 2 | Expected waste \> 0 | **Move to front** |
| 3 | On hand \< forecast demand until the next delivery | **Order** |
| 4 | Otherwise | **Hold** |

**Order quantity** \= round up (cover × 1.20) − units on hand, rounded up to whole supplier packs, never below 0 and never above 500\. Cover is the forecast for each day until the next delivery, with a minimum of 2 days, so a product delivered weekly is ordered for 7 days. The 20% safety buffer applies to forecast demand, not to the shortfall. The quantity is shown on every card where it is above 0, including Discount and Move-to-front cards, so the shop never misses a delivery day.

### **Outcome score (next day)**

| Owner reports | Score |
| :---- | :---- |
| Not sold out, and waste no higher than the card's expected waste | **Right** |
| Not sold out, waste above expected | **Too much** |
| Sold out, waste no higher than expected | **Too little** |
| Sold out and waste above expected | **Mixed** (counted as not right) |
| No check that day | **Unscored** (excluded) |

**Card accuracy** \= Right ÷ all scored cards.

**Waste saved** \= baseline waste − actual waste, never below 0, shown in units, kg and ₦. The baseline waste rate is 8.7% of demand for every product: ordering by feel in the backtest, averaged over 5 synthetic datasets (results/impact\_baseline.csv). It is synthetic and labelled so; replace it with the interview or pilot figure once we have one.

## **Data requirements**

**Firestore holds what the app does each day; BigQuery holds history and results for analysis. No data about shoppers is stored. Owners' stock and decision data is stored under a shop code. Owner emails are kept only on the pilot list.**

| Record | Stored in | Key fields | Kept for |
| :---- | :---- | :---- | :---- |
| products | Config file in repo | product, unit, typical\_demand, shelf\_life\_days, unit\_cost, pack\_size, delivery\_every\_days | Permanent |
| stock\_checks | Firestore | shop\_id, date, product, on\_hand, earliest\_expiry, thrown\_away\_yesterday, sold\_out\_yesterday | Until pilot end (31 Dec 2026 at the latest) |
| cards | Firestore | shop\_id, date, product, action, order\_qty, forecast, on\_hand, days\_to\_expiry, reason, reason\_source (nvidia / template), decision, final\_action, final\_qty, outcome\_score | Until pilot end (31 Dec 2026 at the latest) |
| audit\_log | Firestore | time, user\_hash, event, shop\_id, details | Until pilot end (31 Dec 2026 at the latest) |
| usage | Firestore | user\_hash, date, nvidia\_calls | 30 days |
| sales | BigQuery | date, shop\_id, product, units\_sold, is\_synthetic | Real shops: until pilot end (31 Dec 2026 at the latest); synthetic data: project duration |
| backtest\_results | BigQuery | product, policy, waste\_units, stockout\_days, wape, run\_date | Project duration |
| daily\_kpis | BigQuery | date, shop\_id, cards, approved, edited, rejected, right, too\_much, too\_little | Until pilot end (31 Dec 2026 at the latest) |

**Rules:**

* Every table carries is\_synthetic or a demo shop\_id so synthetic and real data are never mixed.  
* user\_hash \= first 16 hex characters of HMAC-SHA256(email, key); the key is stored in Secret Manager and never in the repo; the email itself is never written.  
* Real owner data (Firestore, BigQuery and audit entries with a real shop id) is deleted within 7 days of a request and when the pilot ends, no later than 31 Dec 2026\. Deletion covers the BigQuery copies and the audit entries. Synthetic and demo data are kept for the project; this is stated on the sign-in screen. Privacy questions and deletion requests: shelfsense26@gmail.com.  
* **Privacy baseline:** ShelfSense follows widely shared-data protection principles (notice, voluntary and withdrawable consent, minimisation, a stated purpose, access and deletion, limited retention, security, and clear disclosure when data goes to another provider). It does not claim compliance with any single country’s law.  
* **Interviews:** interview answers are recorded without names. Contact details for follow-up are collected in a separate form with their own consent line. The interviewer reads the consent statement aloud before the first question.  
* No secrets, personal data or raw downloads (e.g. Kaggle files) go to GitHub. The submission repository (google-cloud-launchpad-showcase) is public, so this applies to every commit, not just the final one.

## **AI requirements (NVIDIA)**

**SEUNA : Reviewed ✅** 

**The AI explains and reads; it never decides quantities. Each AI feature has a fallback, a fixed test set and a pass mark. All models below are the cloud-hosted versions on NVIDIA's API catalog (build.nvidia.com): NVIDIA runs them on its servers and our app calls them over the internet with an API key. We do not download or run any model locally, and Cloud Run only hosts our small Python app.** Owner: Seuna.

|  | F6 — Card reason | F3 — Expiry from photo (not in this release) |
| :---- | :---- | :---- |
| Main model | nvidia/nemotron-3.5-lightning-30b-a3b | nvidia/nemotron-nano-12b-v2-vl |
| Comparison model | nvidia/nemotron-3.5-bolt-e4b | meta/llama-3.2-11b-vision-instruct |
| Endpoint | NVIDIA API catalog, OpenAI-compatible (integrate.api.nvidia.com/v1) | Same |
| Input | The card's numbers only (product, action, qty, forecast, on-hand, days to expiry) | One label photo |
| Output | 1–2 sentences, ≤ 40 words, plain English | JSON: {"expiry": "YYYY-MM-DD" or null, "confidence": "high" or "low"} |
| Settings | temperature 0.2, max 120 tokens | temperature 0, max 60 tokens |
| Timeout and fallback | 8 s → template reason | 8 s, null or low → ask owner to type |
| Test set | 30 fixed cards incl. 5 edge cases | 30+ real label photos with true dates |
| Pass mark | 100% within format; 0 invented products or numbers. Result 23 Nov (Nemotron 3.5 Lightning): 29/30 valid, 1 caught by the validator and shown as the template, 0 invented numbers shown, 0 timeouts, p95 1.55 s | ≥ 90% exact dates; 0 crashes on bad photos |

**Guardrails:**

* Model names come from environment settings, so a renamed or retired model is a one-line change; names are checked on build.nvidia.com each week.  
* Prompts tell the model to use only the given data; output is checked before display (length, numbers match the card).  
* Text read from a photo is treated as data only: a label saying "order 1000" cannot change any quantity (tested).  
* Results, failures and the model choice are written up in docs/evaluation.md, including examples of each failure type.  
* The test set is fixed before any prompt tuning, so results are not tuned to the test.

## **Non-functional requirements**

**These apply to the whole app; each has a number we can test.**

| Area | Requirement | How we check | Owner |
| :---- | :---- | :---- | :---- |
| Speed | Cards for 5 products appear within 10 s of submitting (p95 per NVIDIA call \< 5 s) | Timings logged in the app | Kiaron |
| Speed | Page usable within 5 s on a phone, after the first cold start | Manual test on a mid-range Android | Kiaron |
| Availability | Demo link opens from a logged-out browser during the review window | Cloud Monitoring uptime check | Kiaron |
| Usability | Morning check \+ decisions done in \< 2 min; works one-handed on a 6" screen | Usability tests (stopwatch) | Moses |
| Usability | SUS score ≥ 70; ≥ 4 of 5 testers finish unaided | Usability tests | Moses |
| Accessibility | Readable text size, labels on every field, meaning not shown by colour alone | Checklist review | Kiaron |
| Security | Google sign-in \+ allow-list; Firestore security rules deny all direct client access; the app reaches data only through the backend which enforces shop isolation in code (F1). The Cloud Run service and the nightly job use separate service accounts, not the default one, with no Owner or Editor role. The NVIDIA key is readable only by the service account that calls NVIDIA | Access tests; IAM review; a direct Firestore request with an owner’s token is denied | Djenabou |
| Security | 0 secrets in GitHub; 0 high-severity dependency issues | gitleaks on every push in both repositories; pip-audit (backend) and a dependency audit (app) in CI | Djenabou |
| Security | All inputs validated (ranges, dates, file type and size) | Automated security tests | Djenabou |
| Privacy | No data about shoppers is stored; owners' stock and decision data is stored under a shop code; owner emails only on the pilot list, for sign-in; data deleted within 7 days of a request and when the pilot ends, 31 Dec 2026 at the latest; results reported as totals only, no owner named; testers give consent. Owners see a versioned notice before any data is saved and consent is logged without the email; nothing identifying the shop or the owner is sent to NVIDIA | Data review; consent note | Djenabou |
| Cost | \$0 cloud spend target; \$5 budget alert; max 2 Cloud Run instances; ≤ 100 NVIDIA calls per user per day | Billing report; usage log | Kiaron |
| Maintainability | Rule values in one config file; tests run on every pull request; every PR reviewed by a second member | GitHub Actions; PR history | All |
| Reproducibility | Anyone can run it from the README in \< 30 min | A teammate follows the README on a clean laptop | Moses |

## **Analytics event tracking**

**The app records a small set of events so every KPI can be calculated from data, not estimated.** Owner: Moses (design), Kiaron (implementation). Events are written to Firestore and copied to BigQuery nightly; they contain no direct identifiers (no email, name or phone); user\_hash and shop\_id are pseudonyms and are removed on a deletion request.

| Event | When | Properties | Feeds KPI |
| :---- | :---- | :---- | :---- |
| session\_start | App opened | mode (demo / owner), user\_hash | Usage |
| signin\_refused | Email not on allow-list | user\_hash | Security |
| stock\_check\_started | Form opened | shop\_id | Time to decide |
| stock\_check\_submitted | Form submitted | shop\_id, products\_count | Time to decide |
| card\_shown | Card displayed | product, action, order\_qty, reason\_source, latency\_ms | Fallback rate; speed |
| card\_decided | Approve / Edit / Reject | product, decision, changed\_fields, seconds\_since\_shown | Approval and edit rates |
| outcome\_scored | Next-day check | product, score | Card accuracy |
| nvidia\_error | Timeout or failure | model, error\_type | Reliability |
| usage\_cap\_hit | Daily NVIDIA cap reached | user\_hash | Cost control |

**Time to decide** \= card\_decided (last of the 5\) − stock\_check\_started.

## **Release criteria**

**Two releases: the hackathon MVP on Nov 6 proves the loop works; the final release on Nov 28 proves it works well, safely and with evidence.**

### **Release 1 — Hackathon MVP (Nov 6, closed: open items moved to Release 2\)**

* ☐ Demo shop opens from a public Cloud Run link without sign-in (F1 demo)  
* ☐ Stock check for 5 products saves to Firestore (F2)  
* ☐ Forecast and both baselines computed on synthetic data (F4)  
* ☐ One correct action card per product, covered by passing tests (F5)  
* ☐ NVIDIA reason on each card, with template fallback (F6)  
* ☐ Approve / Edit / Reject logged (F7)  
* ☐ No secrets in the repo; key in Secret Manager  
* ☐ 2-minute demo script rehearsed; hackathon submission confirmation saved and posted in Slack  
* ☐ Improvement list written from Gauntlet and hackathon feedback

### **Release 2 — Final submission (internal Nov 26, deadline Nov 28, 11:59 PM ET)**

* ☐ All Must features done; Should features done or listed as limitations  
* ☐ Google sign-in \+ allow-list working; security tests pass; gitleaks and pip-audit clean  
* ☐ NVIDIA card reasons (F6) evaluated with results in docs/evaluation.md (label-photo reading, F3, is not in this release)  
* ☐ Outcome check and nightly job running for at least 5 days (F8, F10)  
* ☐ Impact page live with the headline KPI vs baseline, labelled synthetic where it is (F9); backend, demo account and backtest follow the same Business rules (v1.2)  
* ☐ AI evaluation, backtest, usability and SUS results written up  
* ☐ README, ≤ 3-page summary, ≤ 8-slide deck and ≤ 5-minute video, all linked from the README  
* ☐ Every member has visible commits and reviewed PRs  
* ☐ Project in the public Mentor-Me-Collective/google-cloud-launchpad-showcase repo, in its own folder under 2026-cohort/ (name confirmed with the program team), with an MIT LICENSE, commented code and a "Future Ideas" section in the README; pull request opened from a team branch (not a fork) to main and left open; all links tested from a logged-out browser

## **Open questions**

**Each question has an owner and a date; answers update this PRD and the change log.**

| \# | Question | Owner | Answer by |
| :---- | :---- | :---- | :---- |
| 1 | Do owners record yesterday's waste reliably, or do we need an even simpler question? | Moses (interviews) | Answered 21 Nov: yes, if it is quick; all 5 owners are willing (3 easily, 2 if very quick) (feedback log) |
| 2 | Are the shelf-life assumptions right for the persona's market (e.g. bread 3 days, milk 7 days)? | Moses | Answered 16 Nov: the app's values (bread 4, tomatoes 6, milk 7, yoghurt 10, eggs 21 days) |
| 3 | Is a 10% safety buffer right, or should it differ per product? | Moses (backtest) | Answered 16 Nov: 20% on demand, same for all products |
| 4 | Which NVIDIA models are live and fastest this week? Answered 23 Nov: the Llama models are retired (HTTP 410); main model nvidia/nemotron-3.5-lightning-30b-a3b, comparison nvidia/nemotron-3.5-bolt-e4b (Seuna's evaluation). | Seuna | Nov 4 |
| 5 | Does the program's Google Cloud access allow Cloud Run, Firestore, BigQuery and Secret Manager in one project? | Kiaron | Nov 4 |
| 6 | Should cards also be available by WhatsApp (next step, out of MVP)? | Team | Answered 21 Nov: all 5 owners prefer WhatsApp; out of MVP scope, top item in Future Ideas (feedback log) |
| 7 | What consent wording do pilot owners and testers need? | Djenabou | Nov 7 Answered Nov 18: two notices, a short tester notice and a full owner consent with a notice version, based on international data-protection principles and not one country’s law. Final wording: notice version 1, 23 Nov 2026 (Djenabou) |
| 8 | Do owners want the reason in Pidgin or Yoruba later? | Moses (interviews) | Answered 21 Nov: not requested; 4 of 5 owners want English, 1 French (feedback log) |
| 9 | Are the pack sizes and delivery days right for Lagos shops? | Moses (interviews) | Partly answered 21 Nov: owners order weekly to a few times a week, which supports the per-product delivery setting; pack sizes were not asked (feedback log) |

