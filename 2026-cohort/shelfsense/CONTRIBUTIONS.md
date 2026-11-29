# Contributions

| Member | Track | Contribution | Where to see it |
|---|---|---|---|
| **Moses Okunlola** (lead) | Cloud data analytics | 3 owner interviews (Lagos ×2, Besançon); interview log and findings; v1.2 business rules; synthetic data generator; forecast and backtest; rule tests; KPIs and Impact baseline; PRD; usability test and SUS form; live app test; evaluation; README and summary | `analysis/`, `docs/PRD.md`, `docs/research/feedback-log.md`, `evaluation.md` |
| **Kiaron Govender** | Cloud engineering | Expo app for Android, iOS and web with offline sync; FastAPI backend on Cloud Run; Firestore data model; Terraform; CI; nightly Cloud Run Job and Cloud Scheduler; BigQuery `daily_kpis`; web deployment | `app/` |
| **Djenabou "Charifa" Alioum** | Cybersecurity | Google sign-in allow-list; Secret Manager handling; least-privilege service accounts; privacy and consent texts; security tests; gitleaks secret scanning in CI | `docs/SECURITY.md`, `.github/workflows` |
| **Seuna Berners-Lee Christina** | AI / NVIDIA | 2 owner interviews (Buea); Nemotron card reasons; output checks; usage caps; rule-template fallback; AI evaluation on 30 cards | `app/` (AI module), `evaluation.md` §3 |

The app was built in Kiaron's repository (`KiaronGovender/shelfsense-app`) and the analysis in Moses's (`moses-okunlola/ShelfSense`). Both were private at the time of submission, so the code from each is included here: the app at tag `v1.0-capstone` in `app/`, and the analysis in `analysis/`.
