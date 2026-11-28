# Privacy and Legal Section (Draft for the README, Written Summary and Presentation)

Drafted for Tselane (Legal/Privacy). This is a design and project note, not legal advice. Items marked "to confirm" must be checked against the official POPIA text and the Information Regulator's guidance before the project is described as compliant. Replace bracketed items when decisions are made.

## Legal and privacy timeline (Nov 7 to Nov 28)

| Dates | Deliverable | Status |
|-------|-------------|--------|
| 7 to 13 Nov | Decisions in `legal-decisions-log.md` settled | Done 21 Nov (retention period still to set) |
| 7 to 13 Nov | Official POPIA text and guidance checked, `scenario-3-medical.md` updated | Done for s14, s32 and the health regulations. Check with a qualified person still to do |
| 7 to 13 Nov | `problem-evidence.md` built with checked sources | To do |
| 7 to 13 Nov | User feedback sessions run (`user-feedback-plan.md`) | In progress (results due 24 Nov) |
| 7 to 13 Nov | Dashboard wording compared with `legal-privacy-workplan.md` wording | To do |
| 14 to 20 Nov | Privacy design checklist completed (below) | To do |
| 14 to 20 Nov | Provider note finished (below) | To do |
| 14 to 20 Nov | Privacy and legal section added to the README | To do |
| 21 to 27 Nov | Written summary (up to 3 pages): legal and privacy parts | To do |
| 21 to 27 Nov | Presentation: privacy slide and demo story | To do |
| 26 to 27 Nov | Final check: every "to confirm" resolved or stated as a limitation | To do |
| 28 Nov | Final submission, 11:59 PM ET | |

---

## 1. README section (draft)

### Privacy and legal approach

ConsentKey is a prototype built with a fictional school. It uses only made-up data, and no real learner, parent or staff information is stored.

**Design principles**
- **The parent decides.** A parent can grant or withdraw consent at any time and sees whether every school system followed the change.
- **A person checks sensitive changes.** Medical, School Trips and Contact Details changes need approval by a named staff member before any system changes.
- **Medical withdrawal restricts, it does not delete everything.** Only authorised staff can see the information, every view is logged, and it is kept only while the learner is enrolled and as long as the school is permitted or required to keep it.
- **Staff have a time limit.** A request is decided within 2 working days or escalated. It is never auto-approved.
- **Every change is provable.** An append-only, hash-chained audit log records who did what and when, and how they were verified. It shows when an entry has been edited.
- **Collect the minimum.** The audit log and data model store IDs, not names, medical details, ID numbers or biometrics.
- **AI assists but does not decide.** An NVIDIA model may draft a request from a parent's message, but the parent must confirm it, and the model never approves or applies a change.
- **Secrets stay secret.** API keys are kept in server-side environment variables and never committed.

**Legal context (not yet reviewed by a qualified person)**
Under South Africa's Protection of Personal Information Act (POPIA), children's personal information and health information are protected categories. As far as the team has found, processing a child's information generally needs the prior consent of a competent person (typically a parent or guardian) unless another lawful ground applies, and consent can be withdrawn. These points are being checked against the Act and the Information Regulator's guidance.

**Limitations of this prototype**
- All data is fictional and held in memory or a local emulator.
- Sign-in is a username and PIN for fictional demo users. It is prototype verification, not production authentication.
- Retention rule agreed (keep while the learner is enrolled, then delete or archive), but the period is not set and deletion is not built.
- The prototype shows accountability and evidence. It does not claim legal compliance.

## 2. Provider note (Google Cloud and NVIDIA)

**Position:** the school remains responsible for personal information even when a cloud or AI provider processes it. Moving to the cloud does not move the responsibility. This is the accountability point from the team's governance notes.

**Roles (not yet reviewed by a qualified person)**
- **School:** responsible party.
- **Google Cloud and NVIDIA:** providers that would process data on the school's behalf (called operators in POPIA, to verify the terms used in the Act).

**In this project**
- Only fictional data is sent to either provider.
- No real personal information, API keys or `.env` files are committed to GitHub.
- The NVIDIA model receives only the text of a parent's message and returns a draft request. It has no access to the audit log or to other systems.

**What a real deployment would need (not yet reviewed by a qualified person)**
- A written agreement with each provider covering security, confidentiality and use of the data.
- Checks on where data is stored and processed.
- Incident handling: who is told, how fast, and by whom.
- Limits on provider access, and a way to delete data.

## 3. Privacy design checklist (complete by Nov 20)

- [ ] Only fictional data anywhere in the project
- [ ] Only IDs stored, not names or medical details
- [ ] No ID or passport numbers and no biometrics collected
- [ ] PINs stored hashed, never in plain text, with limited attempts
- [ ] API keys in server-side secrets, never in the repo
- [ ] Audit log cannot be edited or deleted, and records who, what, when and how the person was verified
- [ ] A parsed message never changes a consent until the parent confirms
- [ ] Retention period decided and written down (rule agreed 21 Nov, period still to set)
- [ ] Firestore security rules written with Thando
- [ ] Google Cloud and NVIDIA described as providers, with real-world agreements noted
- [ ] Limits stated honestly (for example, "a change came from someone who passed these checks, not necessarily the parent")

## 4. Written summary: legal and privacy outline (about half a page)

1. **Problem and legal context:** the consent problem, POPIA basics (competent person, children, health information, withdrawal), with checked sources.
2. **Design response:** staff approval, audit trail, minimal data, parent confirmation of AI-drafted requests.
3. **Risks and mitigations:** someone else making a change, a failed system update, legal rules not fully checked, provider access, overclaiming.
4. **Testing:** the scenario tests, the wrong-role and failed-sync tests, and user feedback from 7 people.
5. **Limits and next steps:** simulated verification, retention, real provider agreements, a legal review by a qualified person.

## 5. Presentation: privacy and legal slide (one slide)

**Title:** "Built to be provable"
- The parent decides, and sees every system follow.
- A person approves sensitive changes.
- Tamper-evident audit trail for every change.
- AI drafts, the parent confirms.
- Fictional data only. Responsibility stays with the school, not the cloud provider.

**Speaker note:** "Automating a decision is easy. Saying who is answerable for it afterwards is harder. ConsentKey makes every consent change provable."

## 6. Final check (Nov 26 to 27)

- [ ] Every "to confirm" in all documents is resolved or written as a limitation
- [ ] Nothing in the README, deck or video claims legal compliance
- [ ] No keys, secrets or real personal data in the repository
- [ ] Parent wording on the dashboard matches what the product really does
- [ ] Sources in the evidence file are all linkable and checked
