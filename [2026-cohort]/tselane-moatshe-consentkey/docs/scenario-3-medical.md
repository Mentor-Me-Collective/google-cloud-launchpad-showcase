# Scenario 3: Medical Withdrawal (Legal and Design Note)

Decided by Tselane on 21 Nov 2026. This is a design note, not legal advice. Every legal point is to be checked with a qualified person and against the official POPIA text before the project is described as compliant.

## The situation

A school may hold a child's medical information (for example an allergy) so staff can keep the child safe. A parent first gives consent. Later the parent withdraws it. The question is what the school does with the information it already holds.

## Decision

When a parent withdraws Medical consent, the school **restricts** the medical information.

- It is visible only to authorised staff, and every view is logged.
- It is kept only while the learner is enrolled, and only as long as the school is permitted or required to keep it.
- The Information Officer (S-02) approves the request and records a reason from a short list. The reason must not contain health details.
- The restriction is completed within **7 days** of approval.
- After the learner leaves, the information is deleted or archived within a period still to be set (see Decision 2, audit retention).
- In the prototype, every request that needs approval, including Medical, follows the same rule: staff have **2 working days**, then the request is escalated. Nothing is ever auto-approved.
- **Urgent medical updates** (for example a new allergy) are a **school process**: the school would aim to action them within 1 working day, with an on-call staff member each week. The prototype does not enforce this and does not mark requests as urgent.

## Why restrict, not delete

If a school can rely on a legal basis other than parental consent, withdrawing consent does not necessarily end all processing. Deleting everything could remove information needed for a child's safety. Keeping everything would ignore the parent's choice. Restricting is the middle path.

## Legal points to verify (Tselane's notes)

| Point | Source and status |
|-------|-------------------|
| Health information is special personal information. Processing is prohibited by default. | POPIA s26. To verify against the Act. |
| For a child, consent comes from a competent person (parent or guardian). | Children's provisions (s34 to s35) and s27(1)(a). To verify. |
| Processing necessary for the establishment, exercise or defence of a right or obligation in law. | s27(1)(b). Quote the Act's own words. |
| Schools may process health information where necessary to provide special support for pupils or make special arrangements connected with their health. Only people bound by confidentiality may process it. | [s32(1)(c) and s32(2)](https://www.acts.co.za/protection-of-personal-information-/32__authorisation_concerning_d). Checked. |
| Keep information no longer than necessary. | Retention rule, believed to be s14. To verify. |
| Health information regulations under s32(6), reported to cover schools for special support. | [Acts Online, March 2026](https://acts.co.za/news/blog/2026/03/popia-health-information-regulations-2025). Read the gazetted text. |

## What the prototype does and does not do

| Part | Status |
|------|--------|
| S-02 approval before any change | Built |
| 2-working-day escalation, never auto-approved | Built (Manoj's branch, PR #3; 165 tests reported passing on the showcase copy) |
| Reason recorded by S-02 (short list, required for every Medical decision; 200-character note) | Built and covered by tests (Manoj, PR #3). Partly built: the note is screened by a keyword check for common health terms, which is not a guarantee |
| Medical note restricted in Learner Records | Built in the simulated Learner Records (Manoj's branch, PR #3; 165 tests reported passing on the showcase copy) |
| Every view of restricted information logged | Built (audit-view logging, Manoj's branch, PR #3) |
| 7-day deadline set at approval, and S-02 can mark the restriction complete | Built (prototype only; code present in the showcase copy) |
| Deletion or archiving after the learner leaves | Not built (documented only; retention period not set) |
| Urgent medical updates in 1 working day, weekly on-call rota, after-hours alerts | School process, not built |

## Wording for parents (dashboard)

"Your request has been sent to the Information Officer. Nothing has changed yet. We will tell you when they respond." After approval: "The school has restricted your child's medical information. Only authorised staff can see it."
