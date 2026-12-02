# LearnLite — Final Engineering Release

## Release Date
28 November 2026

## Application
- Android version: v1.0.0-mvp
- APK: https://expo.dev/artifacts/eas/-hZjFNT_jJluGWwpOfZ4hYDqV72gs8L0Qn9a9-9SvV0.apk

## Backend
- Project: learnlite-514514
- Region: africa-south1
- Service: learnlite-api-staging
- Revision at the 28 November release: learnlite-api-staging-00010-xic
- Traffic allocation: 100%
- Source commit: c735ba1b903f40feada1b843c8bb90ca539de66e
- API: https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app
- Swagger: https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app/docs

## Live AI Acceptance
- Gemini model: gemini-3.8-flash
- Gemini location: global
- Live generation: HTTP 201, 11.95 seconds
- Firestore retrieval: HTTP 200
- NVIDIA Nemotron verification: HTTP 200, 9.99 seconds
- Generated blocks: 2
- Supported claim evaluations: 4/4
- Exact evidence matches: 4/4
- Mock mode: disabled
- Integration and regression tests: 7 passed
- GitHub CI checks: 2 passed

## Runtime Configuration
- Explicit Gemini client lifecycle
- Gemini SDK timeout: 60 seconds
- SDK attempts: 1
- Configurable output token limit: 2048
- Firestore draft persistence
- Firebase teacher authorization
- NVIDIA credentials via Secret Manager

## Release Limitations
- AI content builder demonstrated through REST API.
- AI content builder has no Android UI.
- iOS build is outside the current release.
- Live acceptance used a small two-block lesson.
- Teacher approval remains mandatory.
- The 27-claim evaluation achieved 23/27 agreement,
  below the 90 percent target.
- Global Gemini inference has no South African
  processing-location guarantee.
- Final post-promotion Android smoke test is pending.
- MMC reviewer approval remains pending.

## Rollback
Previous working revision: learnlite-api-staging-00004-pvb

## Repositories
- Development: https://github.com/LearnLite-Cloud-Build/LearnLite
- Submission: https://github.com/Mentor-Me-Collective/google-cloud-launchpad-showcase/pull/3
- Deployment fix: https://github.com/LearnLite-Cloud-Build/LearnLite/pull/22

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
