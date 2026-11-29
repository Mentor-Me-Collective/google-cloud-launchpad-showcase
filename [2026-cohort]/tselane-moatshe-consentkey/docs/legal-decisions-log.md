# Legal and Privacy Decisions Log

Written for Tselane (Legal/Privacy). This is not legal advice. Each decision lists the options and the answer Tselane chose. Legal points must be checked against the official POPIA text and the Information Regulator's guidance before the project is called compliant. Update the status here whenever a decision changes, and tell the team.

| # | Decision | Status | Owner | Target date |
|---|----------|--------|-------|-------------|
| 1 | What the school keeps after Medical withdrawal | **Decided 21 Nov (Tselane), to be checked with a qualified person** | Tselane | 9 Nov |
| 2 | Audit log retention | Rule agreed 21 Nov (keep while enrolled, then delete or archive within a period still to be set); period not set (stated as a limitation) | Tselane | 11 Nov |
| 3 | Time limit for staff approval | **Decided 20 to 21 Nov (team and Tselane)**: 2 working days, 1 working day for urgent medical updates | Tselane | 10 Nov |
| 4 | Contact Details approval rule | **Decided (team Wed 18 Nov, confirmed by Tselane 22 Nov)**: all Contact Details changes need manual approval by S-01 | Tselane | 9 Nov |
| 5 | What the parent sees while a request is pending | **Decided 25 Nov (Tselane)** | Tselane, Manoj | 10 Nov |
| 6 | Who may change consent | **Decided 25 Nov (Tselane): option A, parent or guardian only** | Tselane | 10 Nov |
| 7 | Parsed messages (NVIDIA): what the parent confirms | **Decided 25 Nov (Tselane)** | Tselane, Manoj | 14 Nov |

---

## 1. What the school keeps after Medical withdrawal

**Options**
- **A. Restrict everything.** All medical information is blocked from use. Simple, but may not match what the school is permitted or required to keep (for example emergency care).
- **B. Restrict, except what the school is permitted or required to keep.** Staff (S-02) review each request, record a reason, and the system restricts the rest.
- **C. Do nothing on withdrawal.** Not suitable. Consent can be withdrawn.

**Decided: B (21 Nov, Tselane).** It matches the staff approval step already built.

**Decision wording:** When a parent withdraws Medical consent, the school restricts the medical information. It is visible only to authorised staff, every view is logged, and it is kept only while the learner is enrolled and as long as the school is permitted or required to keep it. The Information Officer (S-02) records a reason from a short list, with no health details. The restriction is completed within 7 days. After the learner leaves, the information is deleted or archived within a period still to be set. Urgent medical updates are actioned within 1 working day by the on-call staff member. [To be checked with a qualified person.]

**Who records the reason:** S-02, from a short list of reasons plus a free-text note that must not contain health details.
**On-call arrangement (school process, not built in the prototype):** each week one named staff member is on duty to action urgent medical updates after hours. ConsentKey does not send after-hours alerts today.

**Legal basis (Tselane's notes, to verify against the official text):**
- Health information is special personal information, and processing is prohibited by default (s26).
- For a child, consent comes from a competent person (parent or guardian), under the children's provisions (s34 to s35) and the consent exception in s27(1)(a).
- s27(1)(b): processing necessary for the establishment, exercise or defence of a right or obligation in law. Quote the Act's exact wording.
- s32(1)(c): schools may process health information where necessary to provide special support for pupils or make special arrangements in connection with their health ([Acts Online, s32](https://www.acts.co.za/protection-of-personal-information-/32__authorisation_concerning_d)). s32(2): only by people bound by a duty of confidentiality.
- Keep it no longer than necessary: retention rule (believed to be s14, verify).
- The Information Regulator issued health information regulations under s32(6), which a March 2026 article says cover schools for special support ([Acts Online](https://acts.co.za/news/blog/2026/03/popia-health-information-regulations-2025)). Read the gazetted text before describing the design as compliant.

**Consequence:** if a school can rely on s32, withdrawing parental consent does not necessarily end all processing, which is why the design restricts and keeps only what is permitted or required, instead of deleting everything.

## 2. Audit log retention

**Options**
- **A. Keep entries while the learner is enrolled plus [period].**
- **B. Keep entries for a fixed period from the date of the change ([period]).**
- **C. Keep indefinitely.** Not recommended: keeping records longer than needed is itself a privacy risk.

**Agreed: A, with the period still to be set.** I have not set a number because it depends on what the law and school policy require.
**Design notes for the team:** add a `retainUntil` field to audit entries, store IDs only (no names or health details), and plan how entries are archived or deleted when the period ends. The hash chain means deleting entries needs a documented method.
**Rule agreed 21 Nov (Tselane):** keep entries while the learner is enrolled, then delete or archive them within a period still to be set. The period (a number of years) is not set because no source has been found for it yet.

**Legal basis (checked against [POPIA s14](https://inforegulator.org.za/wp-content/uploads/2025/08/PROTECTION-OF-PERSONAL-INFORMATION-ACT-4-OF-2013.pdf)):**
- **s14(1):** records are kept no longer than necessary for the purpose, unless (a) a law requires or authorises retention, (b) the school reasonably requires the record for lawful purposes related to its functions or activities, (c) a contract requires it, or (d) the data subject, or a competent person for a child, consents. The best fit for the consent audit trail is (b).
- **s14(3):** if a record is used to make a decision about a data subject, it is kept for any period a law or code of conduct requires. If none does, it is kept long enough for the person to reasonably request access. A consent decision about a child plausibly counts, so this supports keeping entries for some time.
- **s14(4) and (5):** once retention is no longer authorised, the record is destroyed, deleted or de-identified as soon as reasonably practicable, in a way that prevents reconstruction in an intelligible form.
- **s14(6)(b) and (7):** where the school no longer needs the information for its purpose but must keep it "for purposes of proof", processing is restricted. The record may be stored, and used only for proof, with consent, to protect another person's rights, or in the public interest.

**Not used as the basis:** the Tax Administration Act (5 years) and accounting law (7 years). They cover tax and financial records, and a consent audit log is not one, so a 5 or 7 year period needs a source that specifically covers consent records before it is used. Section 14 also has no wording about "audits". In ConsentKey, "audit log" means our record of consent changes, which is different from a financial or compliance audit.

**To confirm:** a period for the consent audit trail, from a school or education department record-keeping rule or advice from a qualified person, and whether the school is public or private (the rules may differ).

## 3. Time limit for staff approval

**Options**
- **A. No limit.** Requests can wait forever.
- **B. 2 working days, then escalate** to the other staff role or a school manager. The request stays pending and is never auto-approved.
- **C. Auto-approve after a limit.** Not recommended for Medical or emergency contacts.

**Decided: B (team meeting 18 and 20 Nov, confirmed by Tselane).** A pending request changes nothing, and is visible on the dashboard.
- Staff have **2 working days** to approve or reject. After that the request is escalated and stays pending. It is never auto-approved.
- **Urgent medical updates** (for example a new allergy) should be actioned within **1 working day** by the on-call staff member. This is a school process. The prototype does not enforce it and applies the standard 2-working-day rule to every request.
- The meeting notes recorded "2 days for parents reviewing requests", which is wrong: the time limit applies to staff.

## 4. Contact Details approval rule

**Decided (team meeting Wed 18 Nov, confirmed by Tselane 22 Nov):** every Contact Details change needs manual approval by the Admin Officer (S-01) before any system changes. This replaces the earlier MVP rule that ordinary Contact Details changes took effect straight away.
**Reason:** contact details, especially emergency contacts, are used for child safety, and a wrong or unauthorised change could send information to the wrong person. A second person checks them.
**Prototype status:** the earlier code on `main` applied ordinary Contact Details changes at once. Confirm with Manoj and Esther that the code now matches this rule.

## 5. What the parent sees while a request is pending

**Decided 25 Nov (Tselane).** While a request waits, the dashboard shows it as "Waiting for approval" with the date it was sent, and the history shows "Sent for staff approval. Nothing has changed yet. It is waiting for a decision." This matches the working app (Manoj's PR #3). Nothing changes in any system until an authorised staff member approves.

## 6. Who may change consent

**Options**
- **A. The parent or guardian only.**
- **B. The parent, or staff acting on their request** (for example a parent phones the school).

**Decided 25 Nov (Tselane): A for the MVP.** Only the parent or guardian changes consent. If B is added later, record the staff member and the reason in the audit log. The System Admin role can manage users but cannot approve or change consent.

## 7. Parsed messages (NVIDIA feature)

**Decided 25 Nov (Tselane).** The rule: the model only drafts a request. The parent sees a plain-language summary ("You asked to withdraw Photos consent for L-101. Is this right?") and confirms with their PIN before anything is submitted. The model never approves or applies a change. If the message is unclear, the system asks the parent instead of guessing.

---
