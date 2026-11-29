# ConsentKey Architecture (C4 Draft)

Draft by Tselane for Manoj and Thando to check. It follows the C4 model: Level 1 (context) and Level 2 (containers). It is based on Manoj's PR #2 description and the earlier Firestore and NVIDIA work. Based on the final build (PR #3).

## Level 1: System context

Who uses ConsentKey and what it talks to.

```mermaid
flowchart TB
  parent["Parent or guardian<br/>(fictional demo accounts)<br/>Changes a consent and sees the result"]
  staff["School staff<br/>Admin Officer S-01<br/>Information Officer S-02<br/>Approve higher-risk changes"]
  ck["<b>ConsentKey</b><br/>Parent consent, staff approval,<br/>fan-out to school systems,<br/>tamper-evident audit trail"]
  sys["School systems<br/>Photo and Media Library<br/>Trips and Events Register<br/>Learner Records<br/>(simulated in this prototype)"]
  nv["NVIDIA NIM<br/>(NVIDIA API catalog)<br/>Drafts a request from a parent's message<br/>(built; not yet live-tested)"]
  parent -->|"Grants or withdraws consent"| ck
  staff -->|"Approves or declines"| ck
  ck -->|"Applies each approved change"| sys
  ck -.->|"Message text, draft returned<br/>parent must confirm"| nv
```

- Parents and staff are fictional demo accounts. Login is a dummy identity picker.
- The three school systems are simulated in memory. Nothing changes in a real system.
- The dotted line to NVIDIA is the draft feature: the parent must confirm before any change is submitted. **Status: built with a manual fallback; not yet live-tested with a real key.**

## Level 2: Containers

What runs inside ConsentKey.

```mermaid
flowchart TB
  parent["Parent"]
  staff["Staff (S-01, S-02)"]
  subgraph docker["Docker container (Cloud Run-compatible, not deployed)"]
    ui["<b>Web interface</b><br/>Next.js and TypeScript<br/>Parent dashboard, staff queue,<br/>audit trail view"]
    api["<b>API and consent connector</b><br/>Approval rules, wrong role blocked,<br/>fan-out, completion history"]
    audit["<b>Audit log</b><br/>Append-only, SHA-256 hash chain,<br/>verifies 'chain intact'"]
    sims["<b>Three simulated school systems</b><br/>Photo and Media Library<br/>Trips and Events Register<br/>Learner Records"]
    ai["<b>Draft service</b><br/>Calls NVIDIA from the server<br/>Key read from environment<br/>(built; not yet live-tested)"]
  end
  fs[("<b>Firestore</b><br/>Local emulator now<br/>Consent state, pending approvals,<br/>audit entries")]
  nv["NVIDIA NIM<br/>API catalog"]
  parent --> ui
  staff --> ui
  ui --> api
  api --> sims
  api --> audit
  api --> fs
  audit --> fs
  api -.-> ai
  ai -.->|"HTTPS, server-side key"| nv
```

| Part | What it does | Google Cloud equivalent |
|------|--------------|-------------------------|
| Docker container | Runs the web interface and API together | Cloud Run (compatible, not deployed) |
| Firestore (emulator) | Stores consent state, pending approvals, audit entries | Firestore, Native mode |
| Environment variables | Hold the NVIDIA key and project settings, never committed | Secret Manager |

## Notes and limits

- Everything runs locally with Docker Compose. Nothing is deployed to Google Cloud.
- Audit entries are saved to Firestore best-effort, so a crash could drop one. The hash chain detects edits but this is not a production guarantee.
- No Firestore security rules yet (Thando).
- The NVIDIA key is read on the server and is never sent to the browser.

## To check

- [ ] Manoj: does the diagram match the merged code (components, arrows)?
- [ ] Thando: is the security and audit description accurate?
- [ ] Is the NVIDIA draft service in the final build?
