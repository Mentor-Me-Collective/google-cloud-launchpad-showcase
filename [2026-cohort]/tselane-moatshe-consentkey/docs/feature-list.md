# ConsentKey Feature List (by owner)

Written by Tselane (Team Lead, Legal/Privacy). Dates follow the programme plan: 14 to 20 Nov integrations, 21 to 27 Nov polish, 28 Nov submission (11:59 PM ET).

## Already built (local prototype)

- Parent consent for Photos, School Trips, Medical, Contact Details (granted / withdrawn / not set)
- Three simulated school systems that must follow each change
- Staff approval: School Trips (S-01), Medical (S-02), Contact Details (S-01, manual approval, team decision Wed 18 Nov). Photos need none.
- Dashboard: changed consent, impact map, completion history
- Append-only SHA-256 hash-chained audit log
- Retry for failed system updates
- Automated tests (count to update after Manoj's branch is merged)

## Must have (14 to 20 Nov)

| # | Feature | Owner | Notes |
|---|---------|-------|-------|
| 1 | Google Cloud: Firestore emulator and Cloud Run container | Thando, Manoj | Meaningful use, not decoration. The programme has said local emulators are accepted. |
| 2 | NVIDIA: model drafts a request from a parent's message | Manoj | Model only drafts. Parent confirms. Keys server-side only. |
| 3 | Real parent PIN verification | Manoj, Esther (data field) | PIN stored hashed, limited attempts, recorded in audit entry. |
| 4 | Parent confirmation step for AI-drafted requests | Manoj | Plain-language summary, "Is this right?" |
| 5 | Pending request state | Manoj | Dashboard shows "Waiting for approval" with date. Nothing changes until approved. |

## Data model and records

| # | Feature | Owner | Notes |
|---|---------|-------|-------|
| 6 | Data model kept in line with the code on main | Esther | Draft v3 matches Manoj's rules. |
| 7 | Audit entries store IDs only, plus a `retainUntil` field | Esther, Thando | Period set after Decision 2. |
| 8 | Verification method recorded in each audit entry | Esther, Thando | Shows how the person was verified. |
| 9 | Firestore security rules | Thando, Tselane (review) | Written with the privacy checklist. |

## Legal and privacy (Tselane)

| # | Feature | Status |
|---|---------|--------|
| 10 | Medical withdrawal handling: restrict, except what the school may or must keep, reason recorded by S-02, restriction completed within 7 days | Decision 1 decided 21 Nov (to be checked with a qualified person) |
| 11 | Audit log retention period | Decision 2: rule agreed 21 Nov (keep while enrolled, then delete or archive). Period still to be set. |
| 12 | Approval time limit: 2 working days, then escalate, never auto-approve. Urgent medical updates: 1 working day is a school process, not enforced by the prototype | Decision 3 decided |
| 13 | Parent-facing wording checked against what the product does | Compare with workplan wording |
| 14 | Privacy checklist, provider note, README privacy section | Due 20 Nov |
| 15 | No claim of legal compliance anywhere | Final check 26 to 27 Nov |
| 16 | User feedback from 2 or 3 people | Plan in `user-feedback-plan.md` |

## Nice to have (only if time allows)

- Emergency-contact scenario (S-01 approval)
- Clearer parent-facing history view
- Escalation notice when a request waits more than 2 working days

## Submission (everyone)

- Written summary (up to 3 pages), presentation and demo video
- Pull request to the showcase repo (do not merge), after GitHub usernames are posted in #mmc-build
- Two #mmc-build threads each week (one meeting recap)
- No keys, secrets or real personal data in the repo
