# ConsentKey Product Brief 

Drafted by Tselane (Lead, Legal/Privacy) for team review. Built from the programme brief, the scenarios and what the team has built so far. Items marked "to validate" are assumptions, not findings.

## One-line summary

ConsentKey lets a parent change a school consent and see that every school system followed the change, with staff approval where needed and a tamper-evident audit trail.

## SDG

**SDG 16: Peace, Justice and Strong Institutions.** The product supports accountable and transparent institutions (the school can prove what it did with a parent's choice). Wording of the specific target to be checked against the UN SDG page before the final submission.

## Target audience

**Primary user: a parent or guardian of a learner at a public primary school** (fictional persona for the MVP).
- Gives consent for four things: Photos, School Trips, Medical, Contact Details.
- Is not technical. Uses a phone or shared family device.
- Wants to change their mind and know the school followed it.

**Secondary users: school staff** who approve higher-risk changes (an admin officer and an information officer in the MVP) and who need a clear record of what they approved.

## The problem

A parent changes one consent setting and cannot tell whether the school's systems followed it. Consent data usually sits in several systems (photos, trip lists, learner records), so one change has to reach all of them. If any system is missed, the school may still use a child's photo or information after the parent said no.

**What is known:** under POPIA, a child's personal information generally needs a competent person's consent unless another lawful reason applies, and consent can be withdrawn (see `problem-evidence.md` for sources, still to be checked against the official text).

**To validate:** how often schools hold consent across several separate systems, and how parents currently find out whether a change was applied. Planned: user feedback in Nov 7 to 13.

## User friction points

1. The parent has no way to see whether a change reached every system.
2. Sensitive changes (medical information, contact details) can be made without a second person's check.
3. If a system fails to update, nobody notices.
4. A child may have access to a parent's phone, so it is hard to know who really made a change.

## Solution (MVP, built and planned)

- Parent dashboard: choose a consent and change it (Scenario 1 built).
- Impact map: which systems a change touches and whether each has updated.
- Completion history: every step of a request, in order.
- Staff approval for higher-risk changes: School Trips and Contact Details changes need S-01, Medical needs S-02. Photos changes need none.
- Append-only, hash-chained audit log that shows when an entry has been edited.
- Retry for failed system updates, so a change is only complete when every affected system has updated.
- Built in the prototype: username and PIN sign-in, Firestore emulator storage, and an NVIDIA model that turns a parent's message into a draft request that the parent must confirm. The NVIDIA step is not yet live-tested.

## Expected value

- Parents can see proof that their choice was followed.
- Schools can show an auditable record of every consent change.
- Failures are visible and fixed, instead of silent.

## Suggested success measures

To agree with Esther (data):
- Share of consent changes completed in all affected systems.
- Share of failed updates that succeed on retry.
- Time from request to completion.
- In user feedback: share of participants who can say whether the change was applied, after seeing the dashboard.

## Google Cloud and NVIDIA (programme requirement)

- **Google Cloud:** Firestore for application data and Cloud Run for the backend. MMC's founder has said much of the work can be completed free with local emulators and containers, and demoed on a local setup. The programme asks teams to say what each service is similar to in Google Cloud (table below).
- **NVIDIA:** a model through the NVIDIA API catalog to turn a parent's message into a draft request. The model never approves or applies a change. The parent confirms first. (Built with a manual fallback; not yet live-tested with a real key.)

### What each part maps to in Google Cloud

| What ConsentKey uses | Google Cloud equivalent | Status in this project |
|----------------------|------------------------|------------------------|
| Firestore (local emulator) | Firestore, Native mode | Emulator in use. Real Firestore possible through environment settings. |
| App in a Docker container | Cloud Run | Container is Cloud Run-compatible. Not deployed. |
| API keys and settings in environment variables | Secret Manager | Environment variables only. Never committed. |
| Audit trail stored in Firestore | Firestore with security rules | Rules to be written (Thando). |
| NVIDIA NIM message drafting | NVIDIA API catalog (nearest Google equivalent: Vertex AI) | To confirm. |

## Out of scope for the MVP

Real school data, real PIN and identity checks, facial recognition or ID numbers, payments, and production deployment.

## Risks and mitigations

| Risk | Mitigation |
|------|------------|
| Someone other than the parent makes a change | Separate PIN, audit log records the verification used, staff approval for higher-risk changes |
| A system fails to update | Change stays incomplete, is visible, and can be retried |
| Legal rules not fully checked | Legal points marked "to confirm", checked against the Act before claims of compliance |
| NVIDIA access or model changes | Confirm access early, keep a fallback, keys server-side only |
| Overclaiming | State plainly that the prototype uses fictional data and prototype-only PIN sign-in |

## Team

| Name | Role |
|------|------|
| Tselane Moatshe | Lead, Legal/Privacy |
| Esther Olatunji | Data |
| Manoj Kasula | Integration |
| Thando Radinne | Security/Audit |

## Open items

- Success measures to be agreed.
- Evidence and user feedback to be gathered (see `problem-evidence.md` and `user-feedback-plan.md`).
- Legal decisions in `legal-decisions-log.md`.
