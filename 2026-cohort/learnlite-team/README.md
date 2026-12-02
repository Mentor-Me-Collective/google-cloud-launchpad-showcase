# LearnLite
## Offline-First AI-Assisted Learning Platform

**Mentor Me Collective | Google Cloud Launchpad | 2026 Cohort**

**Live application:** https://learnlite-edu.web.app

**Learn anywhere. Teach everywhere.**

[Android app download](https://learnlite-edu.web.app) ·
[Application walkthrough](presentation/LearnLite_presentation_video.mp4) ·
[API documentation](https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app/docs)

### 1. Project Overview

LearnLite is an offline-first educational platform designed
to make structured digital learning more accessible in
communities where reliable internet connectivity cannot
always be guaranteed.

The application helps teachers organize learning materials
and classrooms while enabling students to study, complete
activities and track their learning progress.

### 2. Target Audience

- Students in underserved and low-connectivity communities
- Teachers managing digital classrooms and assignments
- Schools and learning organizations seeking accessible
  mobile-first learning solutions

### 3. Problem Statement

Students with unreliable connectivity may lose access to
digital resources and experience interruptions in learning.

Teachers also require accessible tools for managing content,
classrooms, assignments and student performance.

### 4. Sustainable Development Goal

**SDG 4 — Quality Education**

LearnLite supports the goal of improving access to inclusive
and equitable learning opportunities through technology.

### 5. Our Solution

LearnLite combines:

- Teacher and student authentication
- Classroom management and student enrollment
- Learning modules and interactive activities
- Six supported activity types
- Assignments and learning progress
- XP, streaks and hearts
- Community learning modules
- Offline study and later synchronization
- AI-assisted educational content workflows

Mobile features require final real-device acceptance testing.

### 6. Technology Stack

| Technology | Purpose |
|---|---|
| Google Cloud Run | Containerized FastAPI backend |
| Python / FastAPI / Uvicorn | Application API |
| Cloud Firestore | Persistent application and offline synchronization records |
| Firebase Authentication | User identity and verified role authorization |
| Firebase Hosting | Public web application |
| Expo / React Native / TypeScript | Android and browser frontend |
| Google Gemini | Structured AI content generation |
| NVIDIA Nemotron | AI-assisted claim verification |
| Google Secret Manager | Server-side credentials |
| Artifact Registry | Container image storage |
| Docker | Backend packaging |
| GitHub / GitHub Actions | Source control and engineering automation |

Live Gemini generation, Firestore persistence and
NVIDIA verification passed the recorded backend
acceptance test on 28 November 2026.

The AI authoring workflow is available through
teacher-authorized backend APIs. Teacher review
remains mandatory.

### 7. Google Cloud Architecture

The mobile/web application authenticates users through
Firebase and communicates with FastAPI over HTTPS.

FastAPI runs on Google Cloud Run and accesses Cloud Firestore
to manage users, classrooms, modules, assignments, learning
attempts and synchronized records.

Deployment region: africa-south1

Cloud project: learnlite-514514

Architecture and test details:
[Architecture and Testing](docs/ARCHITECTURE-AND-TESTING.md)

### 8. Source Code

Main development repository:

https://github.com/LearnLite-Cloud-Build/LearnLite

The full submission package includes application,
infrastructure, services, tests and documentation under src/.

Source snapshot: 240c5a7

### 9. Setup and Run Instructions

Future scholars should use an isolated development
project rather than modifying the shared staging
environment.

#### Backend

Install Python 3.12 and create a virtual environment.

From the LearnLite submission directory:

```bash
cd src/apps/api
python3 -m venv .venv
source .venv/bin/activate
python -m pip install -r requirements.txt

export GOOGLE_CLOUD_PROJECT="YOUR_DEV_PROJECT_ID"
export CORS_ORIGINS="http://localhost:8081,http://localhost:19006"

python dev_server.py --port 8000
```

Configure a Firebase development project with
Email/Password authentication enabled.

The local API uses temporary in-memory records
and still validates Firebase ID tokens.

Health: http://127.0.0.1:8000/health

API documentation: http://127.0.0.1:8000/docs

For persistent Firestore development, cloud
credentials and container instructions, see the
[backend setup guide](src/apps/api/README.md).

#### Mobile and Web

In a second terminal, from the LearnLite
submission directory:

```bash
cd src/apps/mobile
npm install
cp .env.example .env
```

Fill in `.env` using the Firebase web configuration
from your own development project.

Set:

```dotenv
EXPO_PUBLIC_API_URL=http://localhost:8000
```

Start the browser application:

```bash
npm run web
```

Validate the source:

```bash
npm run typecheck
```

See the [mobile and web setup guide](src/apps/mobile/README.md)
for Android development, native builds,
environment variables and web exports.

#### Security

Do not commit passwords, service-account keys,
AI credentials or local environment files.

Teacher access requires administrator-managed
Firebase custom claims.

Use synthetic test data and isolated development resources.

### 10. Deployed Application

- Public website: https://learnlite-edu.web.app
- Backend API: https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app
- Health endpoint: https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app/health
- Swagger documentation: https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app/docs
- OpenAPI contract: https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app/openapi.json

Protected endpoints require valid Firebase ID tokens.

The backend runs on Google Cloud Run in
`africa-south1`.

Latest verified revision at documentation review:
`learnlite-api-staging-00014-qek`.

### 11. Testing and Verification

Validated backend and infrastructure work includes:

- 147 backend tests passed
- 8 offline sync-engine tests passed
- 11 live authorization checks passed
- 13 live teacher-to-student workflow checks passed
- Live offline sync push, pull, retries and conflicts verified
- Successful Cloud Run deployment and API health checks

These are engineering validation results, not a claim
that all final mobile functionality passed device testing.

### 12. Application Screenshots

Final approved screenshots:
[View Application Screenshots](screenshots/README.md)

### 13. Product Demonstration

Recorded walkthrough (maximum five minutes):
[Watch or Download Presentation Video](presentation/LearnLite_presentation_video.mp4)

Presentation (maximum eight slides):
[View LearnLite Final Presentation](https://docs.google.com/presentation/d/1fBXGhE0Bb7SXsQ4TPOhIih-HsKxrqYipIHWOblvSJ5Y/edit?usp=sharing)

### 14. Project Team and Contributions

| Member | Contribution |
|---|---|
| Elvis Ncube | Cloud engineering, FastAPI backend, deployment, API integration and testing |
| Harold Ormeño Meneses | Mobile/frontend engineering, application integration and Android build |
| Aashma Lama | Project leadership, security coordination and final delivery |
| Reshma Thomas | AI-assisted learning content, evaluation and content integration |
| Ernest Lukheli | Quality assurance, test evaluation and release verification |

Contributor roles and GitHub profiles are listed below.

### 15. Project Summary

[Written Project Summary](docs/PROJECT-SUMMARY.md)

### 16. Known Limitations

- Initial authentication and content downloads require connectivity.
- Offline functionality depends on the device and supported content.
- Final authenticated browser and Android acceptance remain separate checks.
- The advanced AI content builder is API-based in the delivered MVP.
- Teacher approval remains required for AI-assisted content.
- The reported 27-claim AI evaluation achieved 23/27 agreement (85.2%), below the 90% target.
- The successful live AI test used a limited two-block lesson.
- The iOS release is outside the current MVP.
- Production-scale availability and performance have not been established.
- MMC official approval remains pending.

### 17. Future Ideas

Future cohorts can extend LearnLite in several directions:

| Opportunity | Suggested next step |
|---|---|
| Offline reliability | Test restart recovery, interrupted synchronization and conflict resolution on real devices |
| Multilingual learning | Add educator-reviewed content and localized interfaces |
| Accessibility | Audit screen-reader support, contrast and keyboard navigation |
| AI-assisted authoring | Integrate the reviewed AI content workflow into the educator interface |
| AI quality | Expand evaluation datasets and improve agreement beyond the existing target |
| Classroom analytics | Provide actionable learner progress and participation reports |
| Cloud reliability | Establish monitoring, alerting, backup and recovery procedures |
| Cost optimization | Measure Cloud Run, Firestore and AI inference usage before scaling |
| Automated delivery | Expand CI with repeatable environment and end-to-end acceptance checks |
| Education partnerships | Evaluate the product with authorized educators and representative learners |

Begin with the existing setup guides and tests.
Keep new cloud resources isolated and document
any changes to architecture or security.

### 18. License

LearnLite's original software is released under the [MIT License](LICENSE).

Do not assume permission to redistribute third-party images,
sounds, models or other assets until rights are verified.

---

Built by the LearnLite Team for the 2026 MMC Google Cloud
Launchpad Program.


## Final MVP Release and Submission References

- **Source repository:** https://github.com/LearnLite-Cloud-Build/LearnLite
- **Android MVP releases:** https://github.com/LearnLite-Cloud-Build/LearnLite/releases
- **Backend staging API:** https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app
- **Release and testing:** [Release evidence](docs/RELEASE-AND-TESTING.md)
- **Project summary:** [Written summary](docs/PROJECT-SUMMARY.md)

### GitHub Team Contributions

| Member | GitHub profile | Primary responsibility |
|---|---|---|
| Elvis Ncube | [EXMARK-DESIGNS](https://github.com/EXMARK-DESIGNS) | Cloud and backend engineering |
| Harold Ormeño Meneses | [haroldom](https://github.com/haroldom) | Mobile app and integration |
| Aashma Lama | [Aashmalama](https://github.com/Aashmalama) | Leadership and coordination |
| Reshma Thomas | [rshmthomas-cyber](https://github.com/rshmthomas-cyber) | AI content and evaluation |
| Ernest Lukheli | [elukheli-beep](https://github.com/elukheli-beep) | Quality assurance |

### Final Presentation Materials

- **Presentation deck (maximum 8 slides):** [View LearnLite Final Presentation](https://docs.google.com/presentation/d/1fBXGhE0Bb7SXsQ4TPOhIih-HsKxrqYipIHWOblvSJ5Y/edit?usp=sharing)
- **Recorded walkthrough (maximum 5 minutes):** [Presentation Video](presentation/LearnLite_presentation_video.mp4)
- **Android real-device QA report:** Pending team sign-off

The iOS build has not been completed for this MVP.
Recorded AI acceptance results are documented in [FINAL-RELEASE.md](FINAL-RELEASE.md).

<!-- FINAL-DELIVERABLES:START -->
## Final Submission Deliverables

| Deliverable | Resource |
|---|---|
| Written project summary | [Project Summary PDF](docs/PROJECT-SUMMARY.pdf) |
| Markdown project summary | [Project Summary](docs/PROJECT-SUMMARY.md) |
| Presentation video | [Download MP4](presentation/LearnLite_presentation_video.mp4) |
| Educational module | [Module 1 Lesson Plan](docs/Module-1-Lesson-Plan.docx) |
| Technical handover | [Technical Handover](TECHNICAL-HANDOVER.md) |
| Application source | [Source Code](src/) |
| AI evaluation | [Evaluation Evidence](src/ai-verification/) |
| Android application | [Download APK](https://expo.dev/artifacts/eas/-hZjFNT_jJluGWwpOfZ4hYDqV72gs8L0Qn9a9-9SvV0.apk) |
| Live backend | [API Documentation](https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app/docs) |

### Latest AI Acceptance

On 28 November 2026, the enhanced teacher AI API
successfully completed live Gemini generation,
Firestore persistence and NVIDIA Nemotron verification.

The tested candidate is revision
`learnlite-api-staging-00010-xic`.

PR #22 was merged and the verified revision was promoted to 100% traffic at that release. The later domain migration introduced a CORS-only configuration revision.
<!-- FINAL-DELIVERABLES:END -->

## Historical Backend Release — 28 November 2026

- Development PR #22: merged.
- Revision at the 28 November release: `learnlite-api-staging-00010-xic`.
- Traffic allocation: 100%.
- Live health and AI route verification: passed.
- Gemini, Firestore and NVIDIA acceptance: passed.
- Final Android smoke test: pending.
- MMC official acceptance: pending.

[Final Release Documentation](FINAL-RELEASE.md)

<!-- WEB-RELEASE:START -->
## Public Web Application — Signature Edition

**Learn anywhere. Teach everywhere.**

LearnLite is an offline-first, AI-assisted educational
platform designed for students and educators facing
limited or unreliable internet connectivity.

### Official Application Access

- Primary website: https://learnlite-edu.web.app
- Alternative website: https://learnlite-edu.firebaseapp.com
- Legacy website: https://learnlite-514514.web.app
- Android application: Download from the official website.
- API documentation: https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app/docs

### Deployment Infrastructure

- Google Cloud project: `learnlite-514514`
- Cloud region: `africa-south1`
- Frontend: Expo / React Native Web
- Hosting: Firebase Hosting
- Authentication: Firebase Authentication
- Database: Cloud Firestore
- Backend: Google Cloud Run / FastAPI
- Active backend revision at domain release: `learnlite-api-staging-00014-qek`

### Domain Migration

The professional Firebase Hosting address
`learnlite-edu.web.app` is the primary public website.

The legacy address remains operational to preserve
previously shared links.

Both website domains have been authorized in Firebase
Authentication and verified against the backend CORS
configuration.

The backend container image, service account and
non-CORS environment variables were preserved.

### Offline Learning

Downloaded educational content supports offline study
on supported devices. Educators can assign content
while connected for students to access offline.

Initial authentication, content downloads, AI generation
and server synchronization require connectivity.

### Release Verification

- Premium public website visually approved.
- Approved website assets verified.
- Public routes verified.
- Firebase Authentication domains authorized.
- Backend health and CORS checks passed.
- Anonymous access to protected API rejected.
- Full authenticated browser and Android acceptance
  remain separate verification activities.

<!-- WEB-RELEASE:END -->

<!-- FINAL-VIDEO:START -->
## Final Presentation and Application Walkthrough

The previous presentation recording has been replaced
with the final presentation video provided by the
LearnLite team.

- [Watch or Download Final Presentation](presentation/LearnLite_presentation_video.mp4)
- Duration: 4 minutes, 54 seconds
- Resolution: Full HD (1920 x 1080)
- Format: MP4
- Official application: https://learnlite-edu.web.app

<!-- FINAL-VIDEO:END -->
