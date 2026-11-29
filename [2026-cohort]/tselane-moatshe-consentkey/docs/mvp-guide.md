# ConsentKey MVP Guide

Based on the programme brief: a four-week MVP ending with submission on 28 November. Written by Tselane (Lead). Legal points are design notes, not legal advice, and are to be checked with a qualified person.

## The problem

A parent changes one consent setting and cannot tell whether the school's systems followed it. ConsentKey tracks that change across systems, shows the impact, and records staff approval. Every consent change must be provable.

Tselane's model defines what "following the change" means. Everyone else builds and tests from those definitions.

## MVP scope (from the brief)

- One fictional school
- Four data types: Photos, School Trips, Medical, Contact Details
- Three simulated systems
- Three request scenarios
- Verified test-parent access
- Permissions dashboard
- Impact map (which systems a change touches, and their status)
- Staff approval
- Connector and task completion history

## What "followed" means

A consent change counts as followed only when:
1. The request is recorded with who, what, and when.
2. If it needs staff approval, a named staff member has approved it.
3. Every affected system has updated, and each update is logged.
4. The task completion history shows every step as complete.

If any system has not updated, the change shows as incomplete in the impact map.

## Three request scenarios

**Scenario 1: Parent withdraws Photos consent**
A verified test parent withdraws Photos consent for one child. Photos must stop being used in all systems that hold photo data. No staff approval needed. The history shows each system updated.

**Scenario 2: Parent grants School Trips consent**
A verified test parent grants consent for a school trip. The trips system and the contact system update. Staff approval confirms the trip list. The history shows approval and updates.

**Scenario 3: Parent changes Medical consent**
A verified test parent changes a more sensitive detail. Staff approval (S-02) is required before any system changes. If staff reject it, nothing changes and the rejection is logged. If the parent withdraws Medical consent and S-02 approves, the school restricts the medical information (visible only to authorised staff, every view logged), keeping only what it is permitted or required to keep. The restriction is completed within 7 days. After the learner leaves, the information is deleted or archived within a period still to be set. See `scenario-3-medical.md` and `legal-decisions-log.md`.

**Approval rules in the MVP:** Photos changes need no approval. School Trips and Contact Details changes need S-01 (Contact Details manual approval, team decision Wed 18 Nov). Medical needs S-02. See `scenarios.md`.

Each scenario needs: starting state, the parent action, who approves (if anyone), which systems change, and the expected end state.

## Who does what

| Owner | Task |
|-------|------|
| Tselane | Write the three scenarios and the consent model. Legal and privacy research. Approval rules and tests. Facilitate the team. |
| Esther | Check the data: test data, and that all 3 systems agree after each scenario. |
| Manoj | Build the integration: the three simulated systems, the connectors and the completion history. |
| Thando | Test permissions and audit evidence. Security rules so log entries cannot be edited. |

## Programme requirements (from the Scholar Handbook)

- Both Google Cloud and NVIDIA technology must contribute to a meaningful product feature. Each must be explained in the architecture, shown working in the demo, and documented so others can reproduce it.
- NVIDIA feature: NVIDIA NIM turns a parent's free-text message into a draft consent change request, which the parent confirms with their PIN before it applies. The model never approves or applies a change. Status: built with a manual fallback; not yet live-tested with a real key.
- Google Cloud: Firestore for data and Cloud Run for the backend. The programme says most of the work can be done free with local emulators and containers, and the team has been told that local emulators are accepted.
- API keys stay in server-side secrets. No keys or private data on GitHub.
- Final submission: working product and codebase, README, written summary (up to 3 pages), deck (up to 8 slides) and walkthrough video (up to 5 minutes).

## Four-week plan

| Dates | Goal |
|-------|------|
| By 4 Nov | Kickoff. Scenarios, consent model, test data and product brief agreed. Systems named. (Done) |
| 5 Nov | NVIDIA Live Agent Gauntlet (Tselane was accepted). |
| 6 Nov | Hackathon: core journey working end to end (Scenario 1 with a dashboard). |
| 7 to 13 Nov | Test the prototype, gather feedback, fix the biggest issues. Add Scenarios 2 and 3. |
| 14 to 20 Nov | Google Cloud (Firestore) and NVIDIA integrations, reliability testing, documentation. |
| 21 to 27 Nov | Final testing, polish, documentation, presentation and video. |
| 28 Nov | Final submission (11:59 PM Eastern Time). |

The phase dates after 6 November come from another team lead's summary of the guide. Check them against the programme roadmap.

On 6 November every member must register, build and submit at the hackathon. This may need a smaller demo from this scope. The final submission is on 28 November at 11:59 PM Eastern Time. Confirm how the hackathon submission works.

## Open questions

- Audit log retention: rule agreed (keep while the learner is enrolled, then delete or archive). The period is still to be set. (Tselane)
- Medical restriction: decided 21 Nov. To be checked with a qualified person against POPIA s26, s27, s32 and the Information Regulator's health regulations. (Tselane)
- What does the parent see while a request is pending? (Tselane, Manoj)
- NVIDIA feature: live test with a real key still to do before the status is final. (Manoj)
- Confirm the submission deadline (28 Nov, 11:59 PM ET) against the Scholar Handbook. (Tselane)
