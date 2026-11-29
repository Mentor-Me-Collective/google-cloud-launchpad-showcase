# HerSignal

**Your Voice. Your Health History. Your Signal.**

HerSignal is an accessible, privacy-first Android application for tracking chronic symptoms, post-operative recovery, and treatment efficacy, turning everyday voice and text symptom notes into a chronological timeline and a citation-grounded clinician Visit Brief.

Built by **Team HerSignal** for the **Mentor Me Collective — Fall 2026 Cohort**.

- **Presentation Deck (up to 8 slides):** https://docs.google.com/presentation/d/1sJGC03zqFa3DjhBWSOCAh5sru8zk4T1M/edit?usp=sharing&ouid=117134694825555221506&rtpof=true&sd=true
- **Recorded App Walkthrough:** https://app.screencastify.com/watch/Wjyviczw6yJQtRDAYyp2
- **Recorded Presentation Walkthrough:** https://drive.google.com/file/d/1oQL2YI8I--7SYbvj_oYxr0tJvv10RgbS/view?usp=sharing
- **Research & Implementation Summary:** https://docs.google.com/document/d/19XJVIbcK5Wg7w_IURQrKdRRzom3QipPVf_gYoG6WUcs/edit?usp=sharing
- **Clinical Visit Brief Analytics Dashboard:** https://datastudio.google.com/s/naoxqR-mVrA

## Table of Contents
- [UN SDG Alignment](#un-sdg-alignment)
- [Target Audience](#target-audience)
- [The Problem](#the-problem)
- [The Solution & Core Features](#the-solution--core-features)
- [Google Cloud & AI Integration](#google-cloud--ai-integration)
- [Project Structure](#project-structure)
- [Team Credits & Individual Contributions](#team-credits--individual-contributions)
- [Clinical Scope Disclaimer](#clinical-scope-disclaimer)
- [Setup & Run Instructions](#setup--run-instructions)


---

## UN SDG Alignment
HerSignal aligns with **UN Sustainable Development Goal 3: Good Health and Well-Being (Target 3.8)** by empowering patients to capture accurate, structured symptom histories over time and arrive at clinical visits with organized, verifiable health context.

---

## Target Audience
HerSignal is designed for patients managing recurring or fluctuating symptoms, episodic conditions, or post-operative recovery between short clinical appointments—and tested against synthetic validation personas including:
- **Chronic & Fluctuating Symptom Tracking:** Individuals tracking multi-week patterns such as joint stiffness, fatigue, or cognitive fog.
- **Episodic & Post-Op Care:** Patients tracking acute flare-ups, triggers, recovery milestones, or medication responses over time.

---

## The Problem
Patients with recurring or fluctuating symptoms often accumulate weeks or months of health changes between outpatient visits that typically last only 15–20 minutes:
- **Recall Gaps:** Memory is imperfect under stress; research shows **15%** of clinical decisions and recommendations are recalled incorrectly or not at all after one week, and only **49%** are recalled accurately without prompting *(Laws et al., PLoS One, 2018).
- **Fragmented Context:** Notes and observations get scattered across dates, devices, and providers, forcing patients to repeatedly reconstruct their story.
- **Bias & Privacy Concerns:** Patients may want objective symptom summaries without exposing sensitive personal details or demographic attributes unnecessarily.

---

## The Solution & Core Features
HerSignal is an Android app built with **Kotlin (2.2.10)** and **Jetpack Compose (Material Design 3)** using **MVVM** (`ViewModel`, Kotlin Coroutines, `StateFlow`).

1. **Dual-Mode Symptom Intake & Microphone Popup:** Capture symptoms via speech recognition (with a 9-bar live audio level equalizer, streaming transcript preview, emulator test phrases, and global quick-mic access) or structured manual entry across clinical categories (`Pain`, `Fatigue`, `Cognitive`, `Post-Op`, `Joint Stiffness`).
2. **Symptom Timeline & Longitudinal Severity Chart:** View a timestamped, filterable log history with clickable `[LOG_ID]` citations alongside a custom Canvas severity trend chart with moderate (`4/10`) and severe (`7/10`) reference thresholds.
3. **Recovery Calendar & Google Calendar Sync:** Browse logged entries and recovery check-ins on a monthly grid, automatically schedule 48-hour follow-ups for severe flares (`>=7/10`) or medication updates, and export check-ins to Google Calendar.
4. **Context-Aware Clinical AI Navigator:** Use a streaming care chat grounded in de-identified symptom logs, active medications, and check-ins, complete with one-tap navigation chips and clickable `[LOG_ID]` citations.
5. **Clinician Visit Brief & PDF Export:** Synthesize entries into an executive summary, trend overview, recurring patterns, and cited findings, then export a formatted multi-page US-Letter `.pdf` via Android's `PdfDocument` API and `FileProvider`.
6. **Privacy Vault, Bias Mitigation & HIPAA Hardening:** Gate sensitive settings and exports behind `BiometricPrompt`, block screenshots/recents previews with `FLAG_SECURE`, disable backups (`android:allowBackup="false"`), encrypt local Room (`2.7.0`) storage with **SQLCipher (`4.6.1`, AES-256)** and **AndroidKeyStore (`HerSignal_Vault_K1`)**, and isolate optional demographics in a separate AES-256 store with default anonymization on export.
7. **On-Device Clinical Guardrails & Safety (`ClinicalGuardrails`):** Scrub PII deterministically (`[REDACTED_*]`) before AI calls while keeping verbatim logs in the encrypted vault, detect cardiac/respiratory, acute neurological, bleeding, and crisis/self-harm red flags offline with one-tap **911/988** escalation, block prompt-injection/off-topic inputs locally, and verify `[LOG_ID]` citations against vault records.
8. **Adaptive Light & Dark Theme:** Persist System, Light, and Dark appearance modes with synchronized system bar contrast.

---

## Google Cloud & AI Integration
> **Note:** HerSignal **did not use NVIDIA** tools or services in the final application. Safety, PII scrubbing, red-flag escalation, and citation verification are implemented directly via our custom on-device `ClinicalGuardrails` engine and Firebase safety settings.

HerSignal integrates with **Google Cloud / Firebase** (`Firebase BOM 34.17.0`):
- **Firebase AI Logic (`gemini-3.8-flash` & `gemini-3.5-flash-lite`):** Powers structured symptom extraction, Visit Brief synthesis, and context-aware AI Navigator responses with `SafetySetting` (`MEDIUM_AND_ABOVE`) thresholds—without requiring a hardcoded client-side Gemini API key.
- **Firebase Authentication & Cloud Firestore:** Supports Google Sign-In via Jetpack Credential Manager and cloud sync while keeping isolated demographics out of symptom logs and prompts.
- **Firebase App Check:** Provides app attestation to protect backend/AI calls.

---

## Project Structure

```text
app/src/main/java/com/example/
├── ai/          # Gemini AI service and deterministic on-device ClinicalGuardrails engine
├── calendar/    # Recovery check-in scheduler and Google Calendar intent builder
├── data/        # Room entities, SQLCipher database setup, generic LOG_%03d repository, and opt-in demo fixtures
├── export/      # Multi-page PdfDocument generator and FileProvider export
├── firebase/    # App Check setup, Google Credential Manager auth, Firestore sync
├── security/    # AndroidKeyStore crypto wrapper, BiometricPrompt manager, isolated demographics store
├── speech/      # SpeechRecognizer wrapper with RMS metering and emulator test support
└── ui/          # Compose screens (Welcome, Home, Timeline, Calendar, Brief, Security), guardrail & demo banners, dialogs, theme
```

---
## Team Credits & Individual Contributions

* **Antonia Thompson** — *AI Cloud Leader (Workflow & UX/UI Lead)*: Architected the end-to-end user journey workflow, persona mapping, friction-to-feature framework, UX/UI interaction design, and sprint/project tracking.
* **Joyce Matenga** — *Cloud Data Analytics*: Designed the synthetic persona datasets, symptom aggregation and trend metrics, data quality/validation rules, and analytics/visualization specifications.
* **Denise Williams** — *Google DeepMind: AI Research Foundations*: Led AI architecture, voice/transcript processing, retrieval and grounded summary synthesis, and clinical guardrails/safety constraints.
* **Djuana Stroud** — *Cloud Cybersecurity*: Led privacy architecture, data governance standards, access/encryption and security controls, threat modeling, and risk/trust documentation.

---
# Clinical Scope Disclaimer

HerSignal is an informational symptom-tracking and clinician-visit preparation tool. It does not provide medical diagnoses, prescribe or adjust medications, or evaluate medical emergencies, if you experience urgent warning symptoms, contact emergency services (`911`) or crisis support (`988`) immediately.

## Setup & Run Instructions

### Prerequisites
- Android Studio with Android SDK and Gradle configured
- JDK compatible with **Kotlin 2.2.10**
- Firebase project configuration file (`app/google-services.json`) if testing Firebase features[cite: 3.2]

### Build & Test Commands
```bash
# Compile Debug APK
./gradlew assembleDebug

# Run Clinical Guardrails & Core JVM Tests (offline-friendly)
./gradlew :app:testDebugUnitTest --tests com.example.ClinicalGuardrailsTest --tests com.example.ExampleUnitTest

# Run full unit and Robolectric test suite
./gradlew :app:testDebugUnitTest





