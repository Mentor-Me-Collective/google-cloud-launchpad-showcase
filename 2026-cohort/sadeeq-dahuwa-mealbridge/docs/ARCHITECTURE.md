# MealBridge System Architecture

## 1. High-Level Request & AI Pipeline

MealBridge separates **untrusted natural-language voice intake** from **deterministic state transitions** and **human-in-the-loop dispatcher approval**. No AI model ever mutates stop ownership directly.

```mermaid
flowchart TB
    subgraph Client["Dispatcher Web Hub (Tailwind + Jinja2)"]
        UI["Dispatch Board & Voice Intake Station"]
    end

    subgraph API["FastAPI Backend (Cloud Run / Uvicorn)"]
        R1["POST /api/voice-intake"]
        R2["POST /api/approve-all"]
        R3["POST /api/simulate-delivery/{stop_id}"]
        R4["GET /api/board · /api/confirmations · /api/events/{stop_id} · /api/audit"]
    end

    subgraph AI["Dual Cloud AI Layer"]
        STT["Transcriber (Sidecar .txt / NVIDIA NIM Whisper-large-v3)"]
        LLM["Parser (Gemini 2.5 Flash / Rules Fallback)"]
    end

    subgraph Core["Deterministic Safety & Lifecycle Core"]
        SM["State Machine (Single Ownership + Dual Closure)"]
        RE["Reassignment Scorer (Zone + Capacity + Safety Rules)"]
        CS["Older-Adult Contact Script Generator"]
        DB["SQLite (stops, volunteers, dispatch_events, voice_updates)"]
    end

    UI --> R1 & R2 & R3 & R4
    R1 --> STT --> LLM
    LLM -->|"confidence >= 0.80"| SM
    LLM -->|"confidence < 0.80 / injection"| DB
    SM --> RE --> R2
    R2 --> CS
    SM --> DB
    R3 --> SM
```

## 2. Stop Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> scheduled
    scheduled --> at_risk: Volunteer cancellation / delay
    scheduled --> out_for_delivery: Volunteer en route
    scheduled --> needs_escalation: Dispatcher escalation
    at_risk --> reassigned: Dispatcher approves backup volunteer
    at_risk --> needs_escalation: No spare capacity (escalate to dispatcher)
    reassigned --> out_for_delivery: Backup volunteer en route
    needs_escalation --> reassigned: Manual assignment
    needs_escalation --> out_for_delivery: Dispatcher direct delivery
    out_for_delivery --> delivered: Meal delivered
    out_for_delivery --> unable_to_deliver: Delivery blocked
    delivered --> closed: Both delivery_outcome AND contact_outcome set
    unable_to_deliver --> closed: Follow-up contact logged
    closed --> [*]
```

## 3. Data Protection & Guardrails

- **Synthetic Data Only:** Seed data in `data/seed/volunteers.json` and `data/seed/stops.json` uses fictional names and `+1-555-01xx` phone numbers.
- **Prompt Injection Defense:** `RulesBasedFallbackParser` quarantines adversarial instructions (`confidence = 0.1`, `needs_confirmation = True`, `affected_stop_ids = []`).
- **Auditability:** Every stop transition appends an immutable `DispatchEvent` row to `dispatch_events`, queryable per stop via `GET /api/events/{stop_id}`.
