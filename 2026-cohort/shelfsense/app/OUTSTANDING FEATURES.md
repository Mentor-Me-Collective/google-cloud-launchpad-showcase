# ShelfSense Outstanding Features

Status is based on the current repository and the work recorded in this chat. A tick means implementation is present in the repository; it does not imply production deployment or external acceptance.

## Local Google emulator and Firestore migration

- [x] Complete Firestore as the authoritative store for all shop data and remove SQLite dependence from Firestore mode, including forecast history and authentication/session data.
- [x] Verify Firestore-mode data shapes and behavior for all APIs: products, stock checks, cards, decisions, outcomes, snapshot, metrics, and history.
- [x] Validate the configured data backend and require the Firestore emulator when Firestore mode is selected, preventing silent fallback to SQLite.
- [x] Add SQLite-to-Firestore migration command for products, stock checks, cards, decisions, and outcomes.
- [x] Add Firestore document count verification command.
- [x] Preserve all product fields during local shop creation and SQLite-to-Firestore migration, including typical demand and forecast inputs.
- [x] Add pagination and robust handling for large Firestore collections.
- [x] Add emulator integration tests for Firestore reads, writes, migration, idempotency, and multi-shop isolation.
- [ ] Run and verify the complete app flow against Firestore emulator mode. *(Requires live multi-container environment and device testing)*
- [x] Implement Pub/Sub consumers for forecast and analytics events, with retry/dead-letter handling.
- [x] Implement fake GCS label upload, retrieval, and deletion, including file size/type validation.
- [x] Add a clean team setup guide for Docker, emulator startup, environment setup, migration, reset, and smoke testing.

## Offline mode and synchronization

- [x] Persist an offline outbox and retry queued stock checks, decisions, and outcomes after reconnect.
- [x] Expose sync status and pending operation details in the app.
- [x] Define and implement conflict handling for edits made on multiple devices while offline.
- [x] Test reconnect behavior across app restarts, repeated retries, expired sessions, and multiple offline days.

## Authentication and security

- [x] Add local account creation and local sign-in for development.
- [x] Add logout and clear local authenticated state.
- [ ] Replace development local authentication with the intended Google authentication and server-side authorization for the shared team environment. *(Requires cloud OAuth client credentials and external Google project; safety guard preventing LOCAL_AUTH in production projects implemented)*
- [x] Add production session revocation, account administration, and authorization tests.
- [x] Add security scanning to CI and address dependency findings.

## Forecasting, decisions, and outcomes

- [x] Add forecast, on-hand quantity, and days-to-expiry to the action-card API contract.
- [x] Verify forecast, action thresholds, confidence, waste estimates, and order quantities against the PRD, then add exact-boundary tests.
- [x] Verify outcome scoring thresholds against the PRD and ensure scores are derived from observations.
- [x] Complete forecast-history and outcome consistency in Firestore mode.
- [x] Add append-only decision audit tests and manually verify decision history in the app.
- [ ] Manually verify next-day outcome entry and recommendation-card details on mobile and web. *(Manual UI verification)*

## Analytics and Google Cloud course architecture

- [x] Add local SQLite daily KPI aggregation tooling.
- [x] Add Pub/Sub event publishing hooks for stock checks, generated cards, and outcomes.
- [x] Validate Pub/Sub event delivery against the emulator and implement consumers.
- [ ] Move scheduled analytics to the intended Google Cloud services (or their local emulators) and export aggregates to BigQuery. *(Requires live GCP infrastructure)*
- [x] Add reproducible baseline/backtest methodology and data provenance to impact metrics.
- [ ] Add Terraform validation, formatting, security scans, and cost estimation workflow. *(Requires Terraform project files)*
- [x] Add CI for frontend checks, backend tests, Docker build, and emulator integration tests.

## Release and operational readiness

- [x] Verify timezone behavior across device, backend, and container at day boundaries.
- [ ] Complete end-to-end smoke tests using a fresh account and non-demo data. *(Manual physical test flow)*
- [ ] Add production deployment configuration, secrets handling, monitoring, backups, and recovery documentation if deploying beyond local emulators. *(Production cloud deployment)*
- [ ] Complete accessibility, performance, and device usability checks. *(Manual physical test flow)*
- [x] Review and close remaining PRD gaps documented in [PRD-GAP-REVIEW.md](PRD-GAP-REVIEW.md).
