# ShelfSense PRD gap review

**Reviewed:** 7 November 2026
**Repository state:** `dev` at `6f9535c` (`newly: build mmw653onp6454_1`)
**Source:** `ShelfSense — Product Requirements Document (PRD).docx`, v0.1 draft dated 3 November 2026.

## Executive assessment

The repository currently implements a usable, phone-friendly **local demo
prototype** with five sample products, a daily stock-check flow, recommendation
cards, decisions, outcome entry, and an impact/history UI. Its default data
source is explicitly mock mode. The repository does **not** establish that the
PRD's Google Cloud-backed owner product, NVIDIA features, or public deployment
are implemented.

Several core calculations and data flows also differ from the PRD. In
particular, card rules are not the specified business rules, next-day scores
are selected by the user instead of derived from reported outcomes, and the
displayed mock impact is not a backtest comparison. Treat impact and AI claims
as illustrative demo behavior, not measured product results.

This is a repository review, not a check of cloud accounts, external
deployments, team evidence, or program submissions. “Not evidenced” below
means no implementation or proof was found in this repository; it does not
rule out work elsewhere.

## Incorrect or materially different from the PRD

| Priority | PRD | Finding and evidence |
|---|---|---|
| **P0** | F4–F5, Business rules | **Forecast and action-card rules do not match the specified algorithm.** The PRD's forecast is a 50/50 blend of the same-weekday four-week average and seven-day average, with two explicit baselines. The mock engine instead uses a same-weekday mean as soon as two matching samples exist, otherwise a weekday-normalized overall mean or a fixed product profile ([baseline-engine.ts](src/data/mock/baseline-engine.ts#L36)). It does not compute the two stated baseline forecasts. Its action conditions also differ: for example, near-expiry stock with estimated waste is discounted at up to two days, whereas the PRD says move it to the front at two days and discounts only under its one-day/on-hand condition ([baseline-engine.ts](src/data/mock/baseline-engine.ts#L91)). The order quantity omits the PRD's 10% buffer and has no explicit 500-unit cap ([baseline-engine.ts](src/data/mock/baseline-engine.ts#L120)). |
| **P0** | F8, Outcome score | **Outcome score is not calculated from the outcome rules.** The form asks the user to select Right / Too much / Too little, then stores that choice as the rating. It also pre-fills units sold to 80% of prior stock and waste to zero ([next-day-screen.tsx](src/screens/next-day-screen.tsx#L40), [shop-store.ts](src/store/shop-store.ts#L206)). The PRD requires reporting waste and sold-out status, then deriving Right / Too much / Too little / Mixed; the app has no sold-out field in the outcome model ([models.ts](src/types/models.ts#L63)). Consequently, card accuracy and stockout metrics reflect the chosen label, not a reproducible score from observations. |
| **P0** | F9, Impact | **Mock impact can overstate performance and is not the required baseline comparison.** The mock baseline is a fixed product-profile waste estimate, not the result of running the naive policy/backtest on comparable sales data ([metrics.ts](src/data/mock/metrics.ts#L32)). “Saved” units are clamped to zero when observed waste is higher than that estimate, so the display cannot show worse-than-baseline performance ([metrics.ts](src/data/mock/metrics.ts#L33)). “Stockouts” count outcomes labelled Too little, not stockout days ([metrics.ts](src/data/mock/metrics.ts#L40)). The screen also does not show the PRD's approval rate ([impact-screen.tsx](src/screens/impact-screen.tsx#L190)). |
| **P1** | F2 | **Stock validation is looser than required.** The accepted count is 0–999 instead of 0–500, and validation has no 60-day upper expiry bound ([validation.ts](src/utils/validation.ts#L3), [validation.ts](src/utils/validation.ts#L16)). The displayed date choices are narrower than 60 days for the current products, but that UI restriction is not a substitute for validating submitted data. |
| **P1** | F7, Data requirements | **Changing a decision overwrites the previous version.** Both the app store and mock server retain only one decision per card by filtering out the previous record ([shop-store.ts](src/store/shop-store.ts#L198), [mock-server.ts](src/data/mock/mock-server.ts#L98)). This contradicts the requirement to retain both versions and an audit entry when a decision changes. |
| **P1** | F5 | **Cards omit required context.** The `ActionCard` model has no forecast, on-hand quantity, or days-to-expiry fields ([models.ts](src/types/models.ts#L40)); the card UI presents the action, reason, confidence, and expected waste, but not those three required values ([action-card-view.tsx](src/components/action-card-view.tsx#L62)). |
| **P1 / confirm** | Feature list, Business rules | **The implementation stack differs from the PRD's named stack.** The PRD names Streamlit and Python for the UI and recommendation calculations; this repository is an Expo/React Native TypeScript app and calculates mock recommendations in TypeScript ([package.json](package.json), [baseline-engine.ts](src/data/mock/baseline-engine.ts#L1)). Confirm whether the PRD's stack is a hard requirement or an intentionally changed implementation choice. |
| **P2** | F9, Data requirements | **Synthetic-vs-real provenance is not carried through the app's data model or metrics.** The demo has a visible “Demo data” indicator, but records and returned KPI values do not include the PRD's `is_synthetic`/demo-shop provenance fields. Per-number source/provenance and real-vs-synthetic separation are therefore not demonstrated by the implementation. |

## Missing or incomplete functionality

| Priority | PRD | Outstanding work and evidence |
|---|---|---|
| **P0** | F1, Users and roles | Add the PRD's explicit “Demo shop” and “My shop” entry choices. Current onboarding creates a local shop with a four-digit PIN ([welcome-screen.tsx](src/screens/welcome-screen.tsx#L12)); sign-in compares a locally stored PIN hash and creates a random local token ([shop-store.ts](src/store/shop-store.ts#L39)). Google OAuth, allow-list checks, refused-sign-in handling, and a 30-day server-enforced session are not present in the app. |
| **P0** | F2, F4–F7, F9 | Implement and connect the live backend before treating owner data as durable/shared. The app defaults to `API_MODE = 'mock'` ([api.ts](src/services/api.ts#L29)); its mock database is stored locally ([mock-server.ts](src/data/mock/mock-server.ts#L18)). The README lists a proposed REST contract and says to supply a backend URL, but no backend implementation is included ([README.md](README.md#L28)). |
| **P1** | F3 | Implement actual label-date recognition and its acceptance checks. The current mock “reader” guesses an expiry date from the product's typical shelf life rather than examining the image ([mock-server.ts](src/data/mock/mock-server.ts#L70)). The stock screen opens the camera and submits base64, but does not check the PRD's JPG/PNG and 5 MB constraints ([stock-check-screen.tsx](src/screens/stock-check-screen.tsx#L143)). Low-confidence/null handling, owner-confirm-before-acceptance, in-memory-only processing on the server, and the required evaluated image set are not established. |
| **P1** | F6 | Add the NVIDIA explanation integration, output validation, timeout/fallback, and fixed-set evaluation. Current mock reasons are generated by hard-coded templates in the arithmetic engine ([baseline-engine.ts](src/data/mock/baseline-engine.ts#L97)); there is no NVIDIA call or model-selection/evaluation implementation in the repository. |
| **P1** | F7, F11 | Add append-only decision/audit records, including original and final card values, edits, repeated same-day changes, sign-in/refusal events, and user/shop attribution. Current models have no audit record type, and local decisions are one-per-card. |
| **P1** | F8 | Capture yesterday's sold-out yes/no observation as part of the next stock check and derive the outcome score per the PRD, including Mixed and Unscored. Current rating is a separate manual selection and is not joined to an automatically computed score. |
| **P1** | F9 | Replace illustrative metrics with a reproducible naive-baseline backtest and measured outcomes; add stockout days, approval rate over time, and explicit data provenance/source. Document the methodology before presenting the numbers as evidence of waste reduction. |
| **P1** | F10 | Build the 22:00 scheduled job that idempotently copies records to BigQuery, scores cards, writes daily KPIs, and reports failures. No job implementation is in this repository. |
| **P1** | F11 | Implement and test the daily per-user 100-call NVIDIA cap and its template/manual fallbacks. No usage counter or cap is present. |
| **P2** | Analytics event tracking | Add the PRD's named events and required properties, then persist/copy them as specified. The repository's local activity feed is not evidence of the PRD's Firestore-to-BigQuery analytics pipeline. |

## Release readiness

- **Release 1 — Hackathon MVP (target Nov 6):** The target date has passed.
  From this repository, the public Cloud Run demo, Firestore persistence,
  PRD-conformant forecast/action tests, NVIDIA card reasons, and append-only
  decision/audit logging are not demonstrated. The repository alone cannot
  establish that the MVP release criteria passed.
- **Release 2 — Final submission (deadline Nov 28):** Not ready to sign off from
  repository evidence. The owner access/security flow, evaluated AI, measured
  backtest/impact, nightly job, and required evidence/docs are incomplete or
  unverified as described above.

## Not evidenced in this repository — confirm externally or add proof

- **Cloud deployment and operations:** no backend, Firestore rules/configuration,
  BigQuery schemas/jobs, Cloud Run service/job, Scheduler setup, Secret Manager
  setup, IAM definition, Cloud Monitoring check, or deployment pipeline was
  found. The existence and operation of these resources cannot be confirmed
  from the front-end API contract.
- **Evaluation and automated tests:** no project test/spec files or CI workflow
  were found. The PRD's forecast/action automated tests, 30-card and 30+ photo
  AI evaluation sets, pass-rate results, backtest report, and
  `docs/evaluation.md` are not present. The configured typecheck is not evidence
  that these acceptance tests pass.
- **Security, privacy, and cost evidence:** no gitleaks/pip-audit CI checks,
  automated input/security tests, IAM review, deletion/consent evidence, usage
  cap report, budget alert, or cost report was found. The local PIN is not the
  PRD's Google sign-in and allow-list control.
- **Non-functional validation:** no measured mobile cold-start/card-generation
  timings, Cloud uptime evidence, one-handed usability test, SUS results,
  accessibility checklist, or clean-laptop timed setup result was found.
- **Release/team deliverables:** public Cloud Run link, rehearsed demo,
  hackathon confirmation/Slack post, final submission artifacts, external
  repository PR, reviewer evidence, and member contribution evidence require
  confirmation outside this repository.

## Suggested closure order

1. **Make the core loop trustworthy:** agree on one canonical business-rule
   implementation; match the exact forecast/action/outcome rules; retain
   decision revisions; add automated tests for edge cases.
2. **Separate demo from owner access:** provide an isolated synthetic demo and
   implement server-backed Google sign-in/allow-list authorization before
   accepting real shop data.
3. **Implement and evaluate integrations:** label recognition and card reasons
   with the required validation, fallback, fixed test sets, and documented
   results.
4. **Make impact measurable:** implement a reproducible backtest and trustworthy
   outcome/KPI pipeline; label synthetic data and avoid claims unsupported by
   observations.
5. **Complete production and submission evidence:** deploy/secure the Google
   Cloud services, add nightly processing, caps, audit, monitoring, CI checks,
   usability/accessibility tests, and link the required release artifacts.

## Review limitations

This review covers files and configuration present in the checked-out
repository. It does not inspect Google Cloud resources, external repositories,
team communications, or the real deployment. Findings marked “not evidenced”
should be checked with the project owners before being treated as definitively
unbuilt.
