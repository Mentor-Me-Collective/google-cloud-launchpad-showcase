# ClimateOps

*Extreme heat readiness for South Bronx community facilities · SDG 13 (Climate Action)*

**Team**

- Blanca Perez: Team Lead, AI Research
- Justin Mafie: AI Cloud Lead
- Shiksha Kandel: Cloud Cybersecurity
- Kseniya Naumovich: Cloud Data Analytics

**Live app:** [climateops-api-4twvqq3jta-uc.a.run.app](https://climateops-api-4twvqq3jta-uc.a.run.app)

## 1. Research

Extreme heat is the deadliest weather hazard in New York City. The NYC Health Department estimates that about 500 New Yorkers die from heat-related causes each year. Risk is not spread evenly: Mott Haven and Melrose in the South Bronx rate 5 of 5, the highest level, on the city’s Heat Vulnerability Index.

Our research found that the weak link is coordination, not forecasting. The National Weather Service already issues good heat warnings. The problem is what happens next for a facility manager who runs several community sites, such as senior centers, libraries and recreation centers, with a small staff:

- **Warnings don’t name buildings.** A warning covers a whole area, not which site needs attention first.
- **There is no clear priority.** Sites differ in who uses them, how many people are on site and whether the AC works.
- **There is no proof the work was done.** Checklists go out in group chats, with no approval and no record.

We did not interview facility staff during this project, so the readiness tasks follow published NYC heat guidance, and the audience is a stated assumption to test in a pilot.

## 2. Solution

ClimateOps turns a heat warning into a ranked, approved and verified readiness plan in four steps:

1. **Alert:** the app pulls National Weather Service heat alerts for the area.
2. **Rank and brief:** a fixed formula scores each facility from 0 to 100, and NVIDIA AI drafts a readiness brief in which every claim cites its source.
3. **Approve:** a manager reviews the brief. No task can be created until the manager approves that exact version.
4. **Prove and verify:** staff complete tasks and upload a photo, an AI photo check gives a second opinion, and the manager signs off. Every step is logged.

The AI has a deliberately limited job. It never ranks facilities or approves anything; it writes, and it must cite. People make every decision.

## 3. Implementation plan

ClimateOps is a Python backend with a web console, running on **Google Cloud**:

- **Cloud Run** hosts the app and its API.
- **Firestore** stores facilities, briefs, approvals, tasks and the audit log.
- **Cloud Storage** holds staff photo proof in a private bucket.
- **Secret Manager** keeps API keys out of the code.
- **Cloud Scheduler** checks for new heat alerts every 5 minutes.

**NVIDIA NIM** powers two features: **Nemotron 3.5** writes the readiness brief, and **Nemotron Super VL** checks staff photos for three tasks (thermostat at 78°F or below, drinking water available, blinds closed).

Three design choices keep it safe. The approval rule is enforced by the server, not just the screen. A citation check rejects any brief that cites a source that isn’t in the evidence. And if the AI fails, a clearly labelled template brief takes over, so the manager is never left without a plan.

The priority score uses five weighted factors: heat warning level (30), vulnerable users (25), no working AC (20), people on site (15) and low staffing (10). Missing or out-of-date information is flagged and lowers the confidence shown, instead of being treated as good news.

## 4. Timeline

| Phase | What we did |
|---|---|
| Kickoff and scoping | Chose extreme heat in the South Bronx, defined the user and the “manager approves first” rule, and limited scope to heat only |
| Newly hackathon | Built a first mobile prototype in a day, which shaped the ranking and the cited AI brief (kept for reference in a separate repo) |
| Core build | Rebuilt the product as a backend and web console with scoring, the approval gate, tasks and the audit log, and deployed it to Cloud Run |
| AI and data work | Ran NVIDIA smoke tests, compared models and prompts, researched and verified South Bronx facility data, and completed the security review |
| Final features | Added the AI photo check and the improved prompt, loaded the verified facility data, and redeployed |
| Submission | Built the deck, recorded the walkthrough, and finalized the README and this summary |

## 5. Resources

- **Google Cloud:** Cloud Run, Firestore, Cloud Storage, Secret Manager and Cloud Scheduler.
- **NVIDIA NIM API:** Nemotron 3.5 (briefs) and Nemotron Super VL (photo check).
- **Data:** National Weather Service alerts, the NYC Heat Vulnerability Index, and public facility records from NYC Parks and the New York Public Library. Facility status in the demo is labelled sample data.
- **Team:** Blanca led the team and the AI research (model and prompt testing, the photo check). Justin built the backend, console and Cloud Run deployment. Kseniya researched and validated the facility data. Shiksha led security (sign-in and role tests, input checks, Secret Manager and the threat model).

## 6. Risks and how we handled them

| Risk | How we handled it |
|---|---|
| The AI writes something wrong | Every claim must cite a source; the citation check rejects bad briefs; a manager approves before anything happens |
| Missing or stale data | Flagged and shown with a lower confidence level, never scored as zero |
| A model is retired or fails | It happened: NVIDIA retired our first vision model mid-project. We tested and switched, and the template backup covers outages |
| Data privacy and security | Role-based access, each organization’s data kept separate, keys in Secret Manager, and a privacy fix from our security review |
| Overclaiming impact | The demo uses simulated alerts and sample facility status, so we make no claims about lives saved |

## 7. Testing

- **108 automated tests** pass. They cover the approval rules, user roles, scoring, citation checks, organization separation and the photo check. A secret scan finds no keys in the code.
- **AI brief accuracy:** after testing models and prompts, our rewritten prompt raised brief accuracy on our test cases from about 70% to 98–100%.
- **AI photo check:** on 13 labeled test photos, it judged 12 correctly and caught all 6 bad photos. Its one miss was a good photo it marked “unclear,” which sends it to the manager instead of guessing.
- **End to end:** a walkthrough script runs the full journey, from heat alert to manager sign-off, and confirms that tasks are blocked before approval.

## 8. Next steps

1. **Pilot with one facility team** in Mott Haven or Melrose, and interview managers and staff to test our assumptions.
2. **Switch on live National Weather Service alerts** before next summer’s heat season.
3. **Test the photo check on real staff photos,** and add more task types.
4. **Replace the demo logins with real sign-in** for each organization.
5. **Measure impact:** the time from heat alert to an approved plan, and the share of tasks with verified proof.

**What we learned:** the prompt mattered more than the model; AI earns trust when it has a clear, limited job; plan for what you don’t control; and security reviews find real problems.
