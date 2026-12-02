# LearnLite Source Code

Learn anywhere. Teach everywhere.

LearnLite is an offline-first, AI-assisted educational
platform developed by the 2026 MentorMe Collective
Google Cloud Launchpad cohort.

## Start Here

- [Project overview](../README.md)
- [Backend setup](apps/api/README.md)
- [Mobile and web setup](apps/mobile/README.md)
- [Technical handover](../TECHNICAL-HANDOVER.md)
- [Final release](../FINAL-RELEASE.md)
- [MIT licence](../LICENSE)

Live application: https://learnlite-edu.web.app

## Implemented Technology

| Layer | Technology |
|---|---|
| Frontend | Expo, React Native, Expo Router, TypeScript |
| Backend | Python, FastAPI, Uvicorn |
| Web hosting | Firebase Hosting |
| Authentication | Firebase Authentication |
| Database | Cloud Firestore |
| Compute | Google Cloud Run |
| AI generation | Google Gemini |
| AI verification | NVIDIA Nemotron |
| Secrets | Google Secret Manager |
| Containers | Docker and Artifact Registry |
| Collaboration | GitHub and GitHub Actions |

## Repository Structure

| Directory | Purpose |
|---|---|
| apps/mobile/ | Active Android and web application |
| apps/api/ | Active FastAPI backend |
| apps/web/ | Earlier web planning and supporting material |
| content/ | Educational content and Module 1 |
| packages/shared/ | Shared project components |
| packages/sync-engine/ | Offline synchronization components |
| services/ai-content/ | AI content implementation and supporting tools |
| ai-verification/ | AI evaluation evidence |
| infrastructure/ | Infrastructure definitions and scripts |
| tests/ | Supporting project tests |
| docs/ | Architecture, API and security documentation |
| .github/workflows/ | Automation and CI definitions |
| HACKATHON-WARMUP/ | Historical project warm-up materials |

Not every historical directory represents a
separately deployed production service.

## Development Workflow

1. Read the project-level README and architecture.
2. Configure a separate Firebase development project.
3. Start the local backend.
4. Configure and start the mobile/web application.
5. Validate authentication and the intended role.
6. Test the feature with synthetic development data.
7. Submit changes through a reviewed pull request.

## Engineering Status

The MVP implementation and cloud deployment are complete.

The public web application, Android APK and
backend API have been delivered.

The AI content API has passed recorded live
Gemini and NVIDIA verification checks.

See the final release documentation for exact
evidence, known limitations and remaining acceptance
activities.

## Historical Project Material

The November hackathon warm-up and original architecture
planning remain available for educational reference.

They describe earlier stages of the project and
should not override the final implementation guides.

## Security and Responsible Development

Never commit passwords, model credentials,
service-account keys, real learner records
or local environment files.

Use a separate development project and
least-privilege permissions.

## Future Ideas

See the project-level README for proposed
improvements and opportunities for future scholars.
