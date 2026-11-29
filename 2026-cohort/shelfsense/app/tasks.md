# Implementation tasks: F2, F5, F7, F8, F10

This list covers the selected F2, F5, F7, F8, and F10 deliverables. The backend
is a local FastAPI service with SQLite persistence. Firestore, BigQuery, cloud
deployment, and cloud scheduling are deferred. Google sign-in and the
server-managed allow-list are also included at the user's request.

For automated tests, the task includes the minimum expected coverage. Tasks
explicitly marked **Frontend — manual verification** do not require automated
UI tests; verify the listed behavior on-device and in the web preview instead.
Use the exact thresholds and definitions in the PRD as the source of truth
rather than inventing new business rules.

## F2 — Stock check and persistence

- [x] **F2-01: Complete stock-check validation edge-case tests**
  - Accept on-hand counts from 0 through 500 inclusive.
  - Reject counts outside that range and expiry dates beyond the permitted
    60-day window; retain the existing rejection of invalid/past dates where
    applicable.
  - Keep client and server validation consistent.
  - **Tests:** boundary counts (0, 500), below/above range; expiry at the
    allowed boundary, beyond it, invalid date, and past date.

- [x] **F2-02: Verify append-only stock-check persistence**
  - Implement the stock-check endpoint from the existing API contract and
    persist each accepted shop/product/date/count record durably.
  - Associate records with the authorized shop and preserve the event date;
    do not silently replace earlier checks.
  - **Tests:** valid create/read, unauthorized shop access, invalid payload,
    duplicate/retry behavior, and preservation of earlier records.

- [ ] **F2-03: Complete API-client tests for the live stock-check flow**
  - Send validated stock-checks through the existing API service and surface
    server validation/network errors without reporting a false success.
  - Preserve the existing offline outbox/retry behavior.
  - **Tests:** API-client tests for request shape, successful response,
    validation error, network error, and retry without duplicate records.

- [ ] **F2-04: Manually verify the stock-check form**
  - **Frontend — manual verification:** show the 0–500 count limit and enforce
    the 60-day expiry limit in the form; clearly show validation errors and
    confirm a saved check. Verify the form on mobile and web.

## F5 — Forecasts and recommendation cards

- [ ] **F5-01: Verify and complete the PRD forecast calculation**
  - Calculate both specified baselines from the required sales history, then
    calculate the forecast using the PRD's 50/50 blend.
  - Define behavior for insufficient or missing history exactly as specified
    in the PRD; do not substitute a profile estimate without labeling it.
  - **Tests:** known-value examples for each baseline and blended forecast;
    same-weekday history, seven-day history, insufficient history, missing
    days, and rounding.

- [ ] **F5-02: Verify and complete action selection from the PRD rules**
  - Apply the specified Order, Hold, Discount, and Move-to-front conditions
    and precedence using forecast, on-hand stock, and expiry.
  - **Tests:** one case per action, overlapping conditions/precedence,
    zero-stock and zero-demand cases, and exact threshold boundary cases.

- [ ] **F5-03: Verify and complete order quantities and card metrics**
  - Apply the PRD's 10% order buffer and 500-unit cap. Calculate expected
    waste, confidence, discount, and other card outputs using the PRD
    definitions.
  - **Tests:** buffer calculation, rounding, 500-unit cap, zero/negative
    intermediate demand guards, and expected-waste/confidence boundaries.

- [x] **F5-04: Add required recommendation context to the card contract**
  - Include forecast, on-hand quantity, and days-to-expiry in the shared card
    model and API response so the client does not reconstruct them.
  - **Tests:** schema/serialization tests for required fields and representative
    generated cards; reject or explicitly handle incomplete responses.

- [ ] **F5-05: Show the required context on recommendation cards**
  - **Frontend — manual verification:** display forecast, on-hand quantity,
    days-to-expiry, action, reason, confidence, and expected waste legibly on
    each card. Verify narrow screens and long product names on mobile and web.

- [ ] **F5-06: Confirm F5 business rules against the source PRD**
  - The current forecast and recommendation implementation is in place, but the
    precise PRD wording for insufficient-history fallback, confidence,
    discount, and action thresholds was not available during implementation.
    Compare these rules with the source PRD and update code/tests where needed.
  - **Tests:** add known-value and exact-boundary cases from the PRD for each
    baseline, action precedence, confidence, discount, expected waste, and
    rounding.

## F7 — Decision revisions and audit trail

- [x] **F7-01: Define append-only decision and audit records**
  - Record each decision as a new revision, including shop/user, card and
    date, action, original card values, final values, edit details, and
    timestamp. Retain prior revisions when a decision changes.
  - **Tests:** model/schema validation and persistence tests proving a change
    appends a revision and does not mutate or delete the previous one.

- [x] **F7-02: Complete decision revision cases and tests**
  - Update the decision endpoint and client data flow to write approve, edit,
    skip/reject, and subsequent changes as separate records. Make retries safe
    without collapsing distinct user changes.
  - **Tests:** approve/edit/skip cases, two or more changes to one card on the
    same day, retry/idempotency behavior, and shop/user attribution.

- [x] **F7-03: Verify stable chronological decision history**
  - Return all revisions for a card/shop with stable ordering and enough
    fields to compare original and final values.
  - **Tests:** ordering for equal/near-equal timestamps, pagination if used,
    and no omission of repeated same-day revisions.

- [ ] **F7-04: Manually verify decision history**
  - **Frontend — manual verification:** ensure History shows each decision
    revision rather than only the latest state, with the action and outcome
    associated with the correct revision. Verify repeated edits and empty
    history on mobile and web.

## F8 — Next-day observations and outcome score

- [x] **F8-01: Extend the outcome model with sold-out status**
  - Add the required sold-out yes/no observation and retain units sold and
    units wasted. Stop treating a user-selected score as the canonical
    outcome.
  - **Tests:** model/request validation for yes/no, missing, and malformed
    values, plus compatibility handling for existing stored outcomes.

- [ ] **F8-02: Verify outcome thresholds against the source PRD**
  - Implement Right, Too much, Too little, Mixed, and Unscored using the
    PRD's exact rules and thresholds. Persist the derived score alongside
    source observations so it can be reproduced.
  - **Tests:** one or more examples for every score, every threshold boundary,
    sold-out and waste combinations, and incomplete observations producing
    Unscored rather than a guessed score.

- [x] **F8-03: Complete outcome/card matching and idempotency tests**
  - Ensure an observation updates only the intended prior-day card and that
    accuracy/stockout consumers use the derived score and raw observations,
    not a manually selected label.
  - **Tests:** matching by shop/card/date, duplicate submission behavior,
    isolation between shops, and metric inputs for each derived score.

- [ ] **F8-04: Manually verify next-day check entry**
  - **Frontend — manual verification:** collect sold-out yes/no, units sold,
    and units wasted; remove manual score selection and misleading
    pre-filled observations. Verify validation, save/error states, and
    accessibility of controls on mobile and web.

## F10 — Local nightly analytics (BigQuery deferred)

- [x] **F10-01: Define local KPI storage and provenance**
  - Store daily KPI rows in SQLite with shop/date key, card/outcome counts,
    sales/waste/stockout/score totals, provenance and last update time.
  - **Tests:** table/schema coverage and provenance assertions.

- [x] **F10-02: Build a locally runnable idempotent KPI job**
  - Rebuild daily SQLite aggregates from authoritative records and document
    how to invoke it at 22:00 in the shop's timezone.
  - **Tests:** known aggregates, repeat runs, late outcomes, and transaction
    rollback behavior.

- [x] **F10-03: Derive local daily scores and KPIs**
  - Use the F8 scorer and F5 card expectations to write local observed daily
    aggregates. Keep original outcomes and revisions intact.
  - **Tests:** score/aggregation cases, source provenance, and rerun
    idempotency.

- [ ] **F10-04: Configure local 22:00 scheduling when needed**
  - Use the documented command in the developer's local scheduler. No cloud
    scheduler or OS scheduled task is installed by this implementation.
  - **Manual check:** run the CLI for a date and confirm its SQLite KPI row.

## Authentication and offline access (included by user request)

- [x] **AUTH-01: Verify Google sign-in and server allow-list**
  - Verify Google ID-token signature, audience, issuer/expiry and verified email.
    Create API sessions only for an active allow-listed user.
  - **Tests:** invalid token, unverified identity, non-allow-listed account,
    successful login, and shop isolation.

- [x] **AUTH-02: Issue and revoke expiring API sessions**
  - Issue opaque 30-day sessions, store only token hashes, and revoke them on
    sign-out. Do not treat the mock PIN as live API authorization.
  - **Tests:** unauthenticated access, session expiry, and logout revocation.

- [x] **AUTH-03: Support returning-user offline access**
  - Require connectivity for first sign-in. Securely cache native sessions for
    up to 30 days, retain local app data, queue writes and revalidate them on
    reconnect.
  - **Tests:** native storage/session lifecycle and reconnect flow; manual
    verification required on-device. Revocation is delayed while disconnected.

## Dependencies and completion checks

- F5-01 through F5-04 and F8-01 through F8-03 provide the business logic used
  by F10-03.
- F2-02 and F7-02 provide source records required by the local F10 job.
- BigQuery schemas/loads, Firestore, and cloud deployment remain deferred and
  are not completed by the local SQLite implementation.
- For each non-frontend task, run its listed automated tests and record the
  command/result in the relevant implementation PR. For frontend tasks, use
  the manual verification checklist above.
