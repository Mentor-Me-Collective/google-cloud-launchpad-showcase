# ConsentKey Fictional School and Request Scenarios (Draft)

Drafted by Tselane (Lead) for team review. Everything here is made up for testing. No real school, learner, parent or staff member is described. Systems, roles and rules were agreed by the team. Legal points are design notes, to be checked with a qualified person.

## The fictional school

**Jacaranda Heights Primary School** (fictional), a public primary school with about 600 learners, Grades R to 7.

### Test people

| ID | Role | Notes |
|----|------|-------|
| P-001 | Parent (test) | Verified test parent of L-101 |
| P-002 | Parent (test) | Verified test parent of L-102 |
| P-003 | Parent (test) | Verified test parent of L-103 |
| L-101, L-102, L-103 | Learners (test) | Identified by ID only, no names |
| S-01 | Admin officer (staff) | Approves School Trips and Contact Details changes |
| S-02 | Information officer (staff) | Approves medical changes |

### The three simulated systems

| System | Holds | Consent types it follows |
|--------|-------|--------------------------|
| Photo and Media Library | Photos used in newsletters and social media | Photos |
| Trips and Events Register | Trip lists and permission slips | School Trips, Contact Details (for trip emergencies) |
| Learner Records | Medical notes and contact details | Medical, Contact Details |

### The four consent types

Photos, School Trips, Medical, Contact Details. Each is `granted`, `withdrawn` or `not_set`.

### Approval rules in the MVP

These are the agreed MVP rules. Contact Details manual approval was decided by the team on Wed 18 Nov. The legal reasoning is still to be checked with a qualified person.

| Change | Staff approval |
|--------|----------------|
| Photos | None. A parent withdrawing or granting Photos takes effect straight away. |
| School Trips | S-01 (admin officer) |
| Medical | S-02 (information officer) |
| Contact Details (including emergency contacts) | S-01 (admin officer), manual approval |

Reasoning: higher-risk changes (medical information, contact details and school trips) get a second person's check. Photos changes take effect straight away, and every change is still recorded in the audit log.

## What counts as "followed"

A change is followed only when:
1. The request is recorded (who, what, when).
2. Staff approval is recorded, if the scenario needs it.
3. Every affected system has updated, and each update is logged.
4. The task completion history shows every step complete.

If any system has not updated, the impact map shows the change as incomplete.

---

## Scenario 1: Parent withdraws Photos consent

**Plain-language story:** Parent P-001 does not want their child's photos used any more and withdraws Photos consent.

| Item | Detail |
|------|--------|
| Starting state | L-101 Photos: `granted`. Photo and Media Library holds 5 test photos tagged to L-101. |
| Parent action | P-001, verified, withdraws Photos consent for L-101 on the dashboard. |
| Staff approval | Not needed. A parent withdrawing consent takes effect straight away. |
| Systems that change | Photo and Media Library only. |
| What the system does | Marks L-101's photos as blocked from use. Records the change. |
| Expected end state | L-101 Photos: `withdrawn`. Photos blocked. Impact map shows 1 of 1 system updated. |

**Expected completion history**
1. Request received from P-001 (verified)
2. Consent recorded: Photos, `granted` to `withdrawn`
3. Photo and Media Library updated: photos blocked
4. Change complete

**Test it also fails safely:** if the Photo and Media Library does not update, the change must show as incomplete and be retried.

---

## Scenario 2: Parent grants School Trips consent

**Plain-language story:** The school plans a Grade 4 museum trip. Parent P-002 gives consent for L-102 to go.

| Item | Detail |
|------|--------|
| Starting state | L-102 School Trips: `not_set`. Trip "Museum Visit" is open for Grade 4. |
| Parent action | P-002, verified, grants School Trips consent for L-102. |
| Staff approval | Yes. S-01 confirms the learner may join the trip. |
| Systems that change | Trips and Events Register (adds L-102 to the trip list). Learner Records (emergency contact flagged for the trip). |
| Expected end state | L-102 School Trips: `granted`. L-102 on the trip list. Impact map shows 2 of 2 systems updated. |

**Expected completion history**
1. Request received from P-002 (verified)
2. Consent recorded: School Trips, `not_set` to `granted`
3. Awaiting staff approval
4. S-01 approved
5. Trips and Events Register updated
6. Learner Records updated
7. Change complete

**Variation to test:** S-01 rejects the request (for example the trip is full). Nothing changes in any system, the rejection is recorded with a reason, and the parent sees the outcome.

---

## Scenario 3: Parent changes Medical consent

**Plain-language story:** Parent P-003 updates consent for the school to hold and act on L-103's medical information. This is more sensitive, so staff must approve first.

| Item | Detail |
|------|--------|
| Starting state | L-103 Medical: `granted`. Learner Records holds a test medical note for L-103. |
| Parent action | P-003, verified, withdraws Medical consent for L-103. |
| Staff approval | Yes, always. S-02 reviews before anything changes. Reason: the school may still need some medical information in an emergency. Decided 21 Nov: restrict, keep only what the school is permitted or required to keep (to be checked with a qualified person). S-02 has 2 working days to decide, then the request escalates. See `scenario-3-medical.md` for the legal and design note. |
| Systems that change | Learner Records. Trips and Events Register (removes medical flag from trip lists). |
| Expected end state if approved | L-103 Medical: `withdrawn`. Medical note restricted (visible only to authorised staff, every view logged), except what the school is permitted or required to keep. Restriction completed within 7 days. Impact map shows 2 of 2 systems updated. After the learner leaves, the information is deleted or archived within a period still to be set. |
| Expected end state if rejected | No change. Rejection and reason recorded. Parent told what happens next. |

**Expected completion history (approved)**
1. Request received from P-003 (verified)
2. Consent change requested: Medical, `granted` to `withdrawn`
3. Awaiting staff approval
4. S-02 approved
5. Learner Records updated
6. Trips and Events Register updated
7. Change complete

**Test it:** a person who is not S-02 must not be able to approve this change. Thando tests this.

---

## How the team uses these

| Person | Uses the scenarios to |
|--------|-----------------------|
| Esther | Build test data and check all systems agree after each scenario |
| Manoj | Build the three systems and the completion history to match |
| Thando | Test permissions (who can approve) and check the audit evidence |
| Tselane | Confirm the legal rules, such as what happens on Medical withdrawal |

## Open questions

- Medical emergency rule: decided 21 Nov (restrict, keep only what is permitted or required). Still to check with a qualified person against POPIA s26, s27, s32 and the Information Regulator's health regulations. (Tselane)
- Contact Details: all changes need S-01 manual approval (team decision Wed 18 Nov, confirmed by Tselane 22 Nov). Should an emergency-contact change get its own scenario? (Team)
- Time limit for staff approval: decided. 2 working days, then escalate, never auto-approve. Urgent medical updates: 1 working day. Escalation recipient and working-day calendar still to be set (Thando, Tselane).
- What does the parent see while approval is pending? (Tselane, Manoj)
