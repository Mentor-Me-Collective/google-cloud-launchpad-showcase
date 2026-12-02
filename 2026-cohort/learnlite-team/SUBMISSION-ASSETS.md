# LearnLite Submission Assets

- [Project Summary PDF](docs/PROJECT-SUMMARY.pdf)
- [Project Summary Markdown](docs/PROJECT-SUMMARY.md)
- [Presentation Video](presentation/LearnLite_presentation_video.mp4)
- [Module 1 Lesson Plan](docs/Module-1-Lesson-Plan.docx)
- [Technical Handover](TECHNICAL-HANDOVER.md)
- [Application Source](src/)
- [AI Evaluation Evidence](src/ai-verification/)

The Module 1 lesson plan was authored by Reshma Thomas
and retains its educator-review draft status.

The presentation video has been replaced with the final version.
Engineering acceptance results remain documented in the written project summary.

The enhanced backend passed recorded live acceptance on 28 November 2026. PR #22 was merged and the verified revision was promoted. Final Android acceptance remains separately tracked.

## Historical Backend Release — 28 November 2026

- Development PR #22: merged.
- Revision at the 28 November release: `learnlite-api-staging-00010-xic`.
- Traffic allocation: 100%.
- Live health and AI route verification: passed.
- Gemini, Firestore and NVIDIA acceptance: passed.
- Final Android smoke test: pending.
- MMC official acceptance: pending.

[Final Release Documentation](FINAL-RELEASE.md)

- [Application Screenshots](screenshots/README.md)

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

<!-- CURRENT-RELEASE:START -->
## Latest Verified Release Configuration

- Official website: https://learnlite-edu.web.app
- Backend API: https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app
- Google Cloud project: `learnlite-514514`
- Region: `africa-south1`
- Active revision at documentation review: `learnlite-api-staging-00014-qek`
- Traffic allocation at verification: 100%.
- Previous domain-migration rollback revision:
  `learnlite-api-staging-00012-sow`.
- AI acceptance revision: `learnlite-api-staging-00010-xic`.
- Final application walkthrough: updated on 2 December 2026.
- Firebase Hosting, authentication-domain and CORS checks: passed.
- Authenticated browser and final Android acceptance: pending.
- MMC official approval: pending.

Historical revisions above describe the recorded
engineering milestones, not simultaneous active deployments.

<!-- CURRENT-RELEASE:END -->
