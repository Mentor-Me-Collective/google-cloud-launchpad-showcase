# Security Policy

ShelfSense is a student capstone project (Mentor Me Collective / Google Cloud Launchpad, SDG 12.3), not a production service. It still handles shop stock data and an AI service key, so this policy sets the rules for contributors, explains how to report a problem, and states honestly which protections exist today and which were tested.

Last reviewed: 2026-11-27. A control is marked "Verified" only when the security owner tested or inspected it, with the date. Everything else is marked "Not verified".

## Supported versions

Only the latest main and the v1.0-capstone tag are maintained. This is a time-limited project, so older commits are not patched.

## Reporting a vulnerability

Do not open a public issue for a security problem. Contact the security owner directly at shelfsense26@gmail.com.

Please include what you found, where, and how to reproduce it. We aim to acknowledge a report within 7 days. This is a volunteer student team: we work on a best-effort basis, there is no service-level agreement and no reward, but we read every report and fix serious ones first (exposed secrets, access to another shop's data, spending of the AI key).

If you test, please:

- use the demo account and your own data only, never another person's data;
- do not run load or denial-of-service tests, and do not use the AI service beyond normal use;
- stop and report as soon as you can see data that is not yours.

We treat reports made in good faith under these rules as help, not as an attack.

## Rules for every contributor

- **No secrets in the repository, ever.** This covers API keys (including the NVIDIA key), service account keys, passwords, tokens and .env files, in code, configuration, notebooks, screenshots and commit history. Secrets live in Google Cloud Secret Manager. The submission repository is public, so this applies to every commit.
- **If a secret is committed, treat it as compromised.** Revoke or rotate it first, then tell the security owner. Deleting the commit is not enough, because it stays in history and in clones.
- **No shared or default credentials.** Each runtime component uses its own service account with only the roles it needs, never the default Compute Engine account, and no Owner or Editor role. Only the service account that calls NVIDIA can read the NVIDIA key.
- **The server decides who sees what.** The shop is taken from the verified sign-in token, never from the request. Do not rely on the app screens to enforce access.
- **Validate input.** Quantities, dates and any configured value are untrusted: check them on the server before they reach the forecasting logic.
- **Text typed by users, and text returned by the AI, is data, never an instruction.** The AI service's output is checked before display, and nothing it returns can change a quantity.
- **Never send identifying data to NVIDIA.** Requests contain only product names and card numbers, never a shop name, shop_id, email or user_hash. Label photos are not part of this release; if they are added later, strip their metadata first and update the privacy notice.
- **No real owner data outside the production stores.** No real owner data, personal data or raw downloads in GitHub, notebooks, screenshots or chat. Demo and synthetic data are labelled as such.
- **Review before merge.** Changes to main go through a pull request reviewed by a second team member. Both repositories run secret scanning (gitleaks) on every push and pull request.

## If a key or secret leaks

1. Disable the leaked key or credential at its source (Secret Manager version, NVIDIA key page, service account key).
2. Create and deploy a replacement; confirm the service works with it.
3. Tell the security owner and the team lead the same day.
4. Check usage and billing for the exposure period, and write down what happened and what was changed.
5. Do not rewrite history on your own: agree a plan with the team lead first.

## What our own testing found

The security owner tested the live app from a user's point of view on 24 November and retested on 26 November. Real findings, in plain terms:

| Finding (24 Nov) | Result of retest (26 Nov) |
|---|---|
| An address that was not on the pilot list could sign in and get a shop | Fixed. An unlisted address is refused (HTTP 403) in two browsers, and the welcome screen no longer offers account creation |
| A third-party tracking call was made by the app | Fixed. No call to that host in the network check |
| Label-photo screens were still visible although photos were removed from this release | Fixed. The screens are gone and the label route returns 404 |
| The demo had no "synthetic" label | Fixed. The label shows |
| All demo visitors shared one demo shop, so one visitor saw another's entries | Not fixed on 26 Nov. A reset was implemented afterwards; retest pending |
| After sign-out, the next sign-in reopened the same account with no account chooser | Not fixed on 26 Nov. Fix implemented afterwards; retest pending |

## Security design commitments

Feature IDs refer to the PRD. "Not verified" means the control is designed or built but the security owner has not tested or inspected it.

| Area | Commitment | Status |
|---|---|---|
| Sign-in and access | Google sign-in; every request is checked on the server (token signature, expiry, audience, then allow-list); removing an email blocks the next request (F1) | Verified 26 Nov: an unlisted address is refused. Not verified: removal of an email blocking the next request |
| Shop isolation | An owner who asks for another shop's data is refused (F1) | Not verified: the two-account test has not been run on the live app |
| Demo account | Demo sessions are synthetic, labelled, and separate from real shops; visitors do not see each other's entries (F1) | Label verified 26 Nov. Separation between visitors: retest pending |
| Direct database access | Firestore security rules deny all direct client access; the app reaches data only through the backend | Not verified: the deployed rules were not inspected |
| Service accounts | The service runs as its own service account with a minimal role; no user-managed keys | Verified 26 Nov: the Cloud Run service uses a dedicated account holding only the Cloud Datastore User role; no service account has a user-managed key |
| Secrets | The NVIDIA key and the hashing key are kept in Secret Manager; none in the repository or in environment variables | Verified 26 Nov: no secrets in Cloud Run environment variables; access to the NVIDIA secret is limited to the runtime account and the person who adds the key. Not verified: that the keys themselves are stored there, and where the hashing key is kept. Repository scan: see the next row |
| Repository hygiene | .gitignore for secrets and env files; secret scanning on every push and pull request; second reviewer on every pull request | Scanning runs in CI. A full-history scan of the files to be published is a pre-submission check |
| Pilot list and pseudonyms | Owner emails are kept only on the pilot list, readable and editable only by team admins, and not stored with stock data or decisions. Records use a user_hash, a keyed hash (HMAC-SHA256) of the email | Not verified in the deployed code |
| Usage caps | Daily limits on NVIDIA calls: 100 per owner, 20 per demo session, 300 in total; template reasons when a cap is reached (F11) | Not verified |
| Audit log | Sign-ins, refused sign-ins, card decisions, consent, deletion requests and cap hits are logged (F11) | Not verified |
| Input validation | Quantities and dates checked on the server | Not verified |
| AI safety | The AI explains and never decides quantities; output is checked for length and numbers before display, with a template fallback | Not verified |
| Third parties | Only our own hosting, our own API, the image host and Google sign-in are contacted; identifying data is not sent to NVIDIA | Network check verified 26 Nov for the hosts contacted. Payload check: not verified |
| Label photos | Not part of this release; nothing stored | Verified 26 Nov: no photo screens, the label route returns 404, the storage bucket is empty, not public, with public access prevention on |
| Encryption | Encryption at rest and TLS in transit, as provided by Google Cloud | Provided by the platform; not separately tested |
| Branch protection on main | Pull request required before merging | Not verified |

## Data handling in brief

ShelfSense stores stock counts, expiry dates, action cards, decisions, daily usage counters, an audit log and results. It does not store data about shoppers. Owner emails are kept only on the pilot list, to check sign-in; other records use a user_hash and a shop_id, which are pseudonyms and count as personal data when a deletion request arrives. Product names and card numbers are processed by NVIDIA's hosted AI service under its API Trial Terms; label photos are not part of this release. Owners see a versioned privacy notice and consent before any data is saved. Real owner data is deleted within 7 days of a request, and at the end of the pilot, 31 December 2026 at the latest. The demo is synthetic data and is shared: please do not type personal information into it.

## Known limits

- The audit log is an operational record, not tamper-proof, unless events are also written to Cloud Logging. The backend's service account can edit Firestore documents, and Firestore rules do not apply to it.
- Budget alerts notify; they do not stop spending. The real limits are the Cloud Run instance limit and the NVIDIA call caps.
- The NVIDIA key draws on a fixed pool of trial credits (reported by the team, about 1,000 to 5,000), and the key is limited to roughly 40 requests a minute. Daily caps slow the use of the pool; they do not protect it over a long judging period.
- Sessions last up to 30 days, and the app caches data on the device for offline use. This is acceptable only because the allow-list is checked on every request. Use a private window on a shared computer.
- The demo is shared between visitors until the reset is confirmed to work; it holds synthetic data only.
- Some cloud configuration items were still being confirmed when this was written. Until the security owner marks a row above as verified, treat it as not verified.
- No penetration test or external review has been done. Our own tests are the ones described above.
- Scope: physical security of shops, payment data, supplier integrations and denial-of-service at scale are out of scope for this project.
