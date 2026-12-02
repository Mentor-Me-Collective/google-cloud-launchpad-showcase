# LearnLite Backend API

The backend is a Python 3.12 and FastAPI application
that powers LearnLite's student and educator experiences.

## Technology

- Python 3.12
- FastAPI and Uvicorn
- Firebase Authentication
- Google Cloud Firestore
- Google Cloud Run
- Google Cloud Storage integration
- Google Gemini SDK
- NVIDIA Nemotron integration
- Docker

## Application Structure

| File or directory | Purpose |
|---|---|
| main.py | FastAPI entry point, authentication and router registration |
| app/ | Classroom, module, assignment, learner and offline services |
| ai_content_api/ | AI content generation and review workflows |
| tests/ | Backend regression and integration tests |
| dev_server.py | Local development server |
| memory_firestore.py | In-memory Firestore-compatible development store |
| requirements.txt | Python runtime dependencies |
| Dockerfile | Cloud Run container definition |

## Prerequisites

- Python 3.12
- pip and Python virtual environments
- A Firebase project with Email/Password authentication enabled
- Firebase web application configuration
- Google Cloud CLI for persistent cloud-backed development
- A separate development project rather than the shared live project

## Install Dependencies

Run from this directory:

```bash
python3 -m venv .venv
source .venv/bin/activate
python -m pip install -r requirements.txt
```

On Windows PowerShell, activate the virtual environment
using `.venv\Scripts\Activate.ps1`.

## Option A: Local In-Memory Development

This is the recommended starting point for future scholars.

```bash
export GOOGLE_CLOUD_PROJECT="YOUR_DEV_PROJECT_ID"
export CORS_ORIGINS="http://localhost:8081,http://localhost:19006"

python dev_server.py --host 127.0.0.1 --port 8000
```

The API is available at:

- http://127.0.0.1:8000/health
- http://127.0.0.1:8000/docs

This mode uses temporary in-memory application records.

Real Firebase ID tokens are still required. The local
development server verifies token signatures and expiry,
but does not perform the production revocation check.

A teacher account receives the sample Module 1 content
on its first authenticated request, when the source
content file is available.

Data disappears when the server stops. The in-memory
mode is not intended for production deployment.

Use `--no-seed` to disable automatic sample content.

For a physical device on a trusted development network,
use `--host 0.0.0.0` and connect through the computer's
local IP address. Do not expose this development
server publicly.

## Option B: Persistent Firestore Development

Create an isolated Google Cloud development project,
configure Firebase Authentication and create a
Firestore database in Native mode.

Ensure your development identity has the necessary
least-privilege permissions.

```bash
gcloud auth application-default login

export GOOGLE_CLOUD_PROJECT="YOUR_DEV_PROJECT_ID"
export CORS_ORIGINS="http://localhost:8081,http://localhost:19006"

gcloud auth application-default set-quota-project \
  "$GOOGLE_CLOUD_PROJECT"

python -m uvicorn main:app \
  --host 127.0.0.1 \
  --port 8080
```

The API is available at:

- http://127.0.0.1:8080/health
- http://127.0.0.1:8080/docs

Persistent operations require authorized Firestore access.

Firebase users require valid ID tokens. Teacher privileges
are determined by verified Firebase custom claims.

A trusted project administrator must assign teacher
claims. Do not grant teacher permissions from the client
or by editing an untrusted profile field.

## Container Build

From this directory:

```bash
docker build -t learnlite-api .
```

Cloud deployment requires an appropriately configured
runtime identity, environment variables and authorized
cloud resources. Do not copy the existing staging
project's credentials into a new development environment.

## Testing

From this directory, with the virtual environment active:

```bash
python -m pip install pytest httpx
python -m pytest tests -q
```

Review each integration test's environment requirements
before executing tests that depend on external services.

Use isolated test data and a separate development project.

## AI Content Integration

The integrated backend provides teacher-authorized
API routes for generation, claim verification,
draft editing, approval and export.

Gemini generates structured educational content.
NVIDIA Nemotron assists with claim verification.

Teacher review remains mandatory. AI output must
not be treated as independently certified educational fact.

Live AI calls require separate model access,
credentials and runtime configuration.

See the AI implementation and supporting documentation:

- [AI content service](../../services/ai-content/)
- [AI evaluation evidence](../../ai-verification/README.md)
- [Release documentation](../../../FINAL-RELEASE.md)

## Security

- Never commit passwords, private keys or model credentials.
- Use Application Default Credentials for development.
- Use dedicated runtime service accounts on Cloud Run.
- Store server-side secrets in Secret Manager.
- Maintain explicit CORS origins.
- Never bypass Firebase token validation.
- Do not use real learner data in test fixtures.

## Operational Status

The FastAPI backend has been implemented and deployed.
See the project-level release documentation for the
latest verified deployment and outstanding acceptance
activities.
