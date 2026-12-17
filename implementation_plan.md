# BandPilot – Implementation Plan (5 Milestones)

**Target Product:** BandPilot – IELTS Writing & Speaking AI Coach (`com.bandpilot.app`)  
**Targets:** `compileSdk = 36`, `targetSdk = 36` (Android 16), `minSdk = 24`, Kotlin + Jetpack Compose + Material 3 + Navigation 3 + Room + DataStore + Ktor + RevenueCat + Cloudflare Worker (`gemini-3.5-flash-lite`)

---

## Pre-Milestone Environment Observation

During workspace inspection on this MacBook Air (Apple M2, 8 GB RAM):
- Installed: `android` CLI `1.1.17123800` (`/opt/homebrew/bin/android`), Java `17.0.10`, Node `v26.0.0`, npm `11.12.1`.
- Not yet installed: `/Users/shlok/Library/Android/sdk` currently has no `platforms/`, `build-tools/`, `platform-tools/`, `emulator/`, or AVDs.
- Network note: Inside Antigravity's proxied shell (`HTTPS_PROXY=127.0.0.1:50347`), `android sdk list` / `android create --list` currently fail with `javax.net.ssl.SSLHandshakeException: (certificate_unknown) the OS distrusts dl.google.com`. Milestone 1 includes resolving SDK & template installation cleanly (either via your local terminal trusting/bypassing the proxy cert or configuring the SDK packages before running `android create`).

---

## Milestone 1: Environment Bootstrap, Project Scaffold, Theme & Navigation Shell

**Goal:** Install Android 36 SDK/emulator tooling, scaffold a clean Kotlin Compose Gradle project via `android create`, establish Material 3 dark-mode design tokens, edge-to-edge setup, and Navigation 3 skeleton across the 4 core screens + Paywall sheet stub.

### Tasks
1. **SDK & AVD Setup (`android` CLI):**
   - Verify/install `platforms/android-36`, `build-tools`, `platform-tools`, `emulator`, and an `arm64-v8a` Android 36 system image (`google_apis_playstore` or `google_apis`).
   - Create a lean ARM64 AVD (`bandpilot_api36`, 2048 MB RAM) suited for an 8 GB host.
2. **Project Scaffold:**
   - Run `android create empty-activity` for `BandPilot` (`com.bandpilot.app`, `minSdk = 24`).
   - Configure `gradle/libs.versions.toml` and `app/build.gradle.kts` (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`, AGP 9 built-in Kotlin, Compose Compiler plugin, KSP, Navigation 3, Room, DataStore, Ktor Client, Kotlinx Serialization, RevenueCat `purchases`, `buildFeatures.buildConfig = true`).
   - Configure `gradle.properties` (`org.gradle.jvmargs=-Xmx2048m`) and `AndroidManifest.xml` (`RECORD_AUDIO`, `INTERNET`, `android:windowSoftInputMode="adjustResize"`).
3. **Design System & App Shell:**
   - Implement `ui/theme/` (`Color.kt`, `Type.kt` with `tnum` helper styles, `Shape.kt`, `Theme.kt`) strictly locked to the `#0B0F14` obsidian dark-mode palette (`#141A23` cards, `#F3F6FA` text, `#22C55E` emerald, `#F59E0B` amber).
   - Implement `MainActivity` (`enableEdgeToEdge()`) + `BandPilotApplication` + `AppContainer`.
   - Set up Navigation 3 (`NavDisplay`, `@Serializable NavKey` routes `HomeRoute`, `WritingRoute`, `SpeakingRoute`, `ReportRoute`, and `rememberViewModelStoreNavEntryDecorator()`) with clean placeholder composables and a `PaywallModalBottomSheet` shell.

### Verification
- `./gradlew assembleDebug testDebugUnitTest` passes.
- `android emulator start` boots AVD, `android run --debug` launches `BandPilot`.
- `android layout -p` and `android screen capture` confirm dark-mode obsidian UI renders cleanly edge-to-edge without status/navigation bar clipping.

---

## Milestone 2: Local Persistence, 30-Prompt Offline Bank & Home / Exam Hub

**Goal:** Build the offline IELTS prompt banks, Room + DataStore persistence layer, and complete the **Home / Exam Hub** screen so users can land directly on Home and launch a mock test in 2 taps.

### Tasks
1. **Bundled JSON Prompt Banks (`assets/prompts/`):**
   - Author `writing_prompts.json` with **15 realistic IELTS Academic prompts** (mix of Task 1 Academic—including structured chart/table summary data rendered cleanly in Compose—and Task 2 essays).
   - Author `speaking_prompts.json` with **15 realistic IELTS Speaking sets** (Part 1 personal Q&A, Part 2 Cue Card with topic + 4 prompts, Part 3 abstract discussion questions).
   - Build `AssetPromptRepository` with unit-tested JSON deserialization and prompt selection helpers.
2. **Room Database & DataStore:**
   - Implement `AttemptEntity`, `MistakeLogEntity`, `AttemptDao`, `MistakeLogDao`, and `BandPilotDatabase` (with schema export).
   - Implement `UserPreferencesRepository` (DataStore Preferences) tracking `freeWritingUsed`, `freeSpeakingUsed`, `examPassUnlocked`, and `BuildConfig.DEBUG`-gated `debugMockPurchaseEnabled`.
   - Note on free-mock rule: users receive **1 free Writing mock** and **1 free Speaking mock** (each module tracks its own free test; Paywall triggers only after completing & viewing a free mock's report).
3. **Home / Exam Hub UI (`HomeScreen` + `HomeViewModel`):**
   - **Estimated Band Score Card:** Computed from recent saved attempts (or clean empty-state prompt `"Complete your first mock to establish your Band baseline"`).
   - **Remaining Free Test Badge:** Clearly displays remaining free Writing/Speaking mocks (or `"Exam Pass Active"` when unlocked).
   - **Quick-Start Action Cards (2-tap start):** `"Timed Writing Mock"` (Task 1 / Task 2 choice sheet/selector directly into simulator) and `"Speaking Simulator"` (quick start into next/selected Speaking set).
   - **Segmented History Section:** Toggle between `"Recent Mocks"` (tap to open `ReportRoute`) and `"Mistake Log"` (displays saved Band 8+ sentence upgrades locally without adding a 5th screen).

### Verification
- JVM unit tests for `AssetPromptRepository`, `UserPreferencesRepository`, and Room DAOs (`AttemptDao`, `MistakeLogDao`).
- `android run --debug`, `android layout -p`, and `android screen capture` verifying Home screen hierarchy, typography contrast, and 2-tap launch into Writing/Speaking routes.

---

## Milestone 3: Timed Writing Simulator & Voice-First Speaking Simulator

**Goal:** Deliver both exam-grade interactive simulators with strict IELTS timing, live word counting, native `SpeechRecognizer` voice capture, audio-pulse visualization, and full IME edge-to-edge ergonomics.

### Tasks
1. **Timed Writing Simulator (`WritingScreen` + `WritingViewModel`):**
   - Supports **Task 1 (20:00, 150-word minimum)** and **Task 2 (40:00, 250-word minimum)** with ability to cycle/pick from the 15 bundled prompts before starting.
   - Strict countdown timer (`tnum` numerals) turning `#F59E0B` Amber when `< 2:00` remain; tapping Pause/Back opens a **Pause / Exit Confirmation Dialog** (timer pauses only on confirmation or explicit pause state).
   - Live word counter badge (`e.g. 168 / 250 words`) turning `#22C55E` Emerald once the minimum (`150` / `250`) is met and `#F59E0B` Amber below minimum.
   - Distraction-free text editor properly inset for the soft keyboard (`fitInside(WindowInsetsRulers.Ime.current)` / `adjustResize`) so neither prompt header toggle nor Submit button is obscured.
2. **Speaking Simulator (`SpeakingScreen` + `SpeakingViewModel` + `SpeechCaptureController`):**
   - Flows seamlessly through **Part 1 (Q&A)** -> **Part 2 (1-minute Prep Countdown + 2-minute Cue Card Talk)** -> **Part 3 (Follow-up Discussion)** from the 15 bundled Speaking sets.
   - Runtime `RECORD_AUDIO` permission request + `SpeechRecognizer.isRecognitionAvailable()` check with graceful fallback to editable transcript entry if device/emulator lacks speech recognition services.
   - Live partial transcription (`onPartialResults` + `onResults`) with automatic segment stitching across speech pauses during Part 2's 2-minute monologue.
   - Smooth Compose **Audio-Pulse Visualizer** driven in the draw phase (`Canvas` / `graphicsLayer`) by `onRmsChanged(rmsdB)`.
   - Editable per-part/combined live transcript view and `"Submit for Band Report"` action.

### Verification
- Unit tests for word counter edge cases, IELTS countdown state machine (Task 1/Task 2/Part 2 prep+talk), and transcript segment stitching.
- `android run --debug` + `android input` interaction test verifying timer countdown, pause confirmation dialog, live word counter threshold transition (`< 150` Amber -> `>= 150` Emerald), IME-open layout check, and Speaking permission/visualizer/transcript UI via `android layout -p` and `android screen capture`.

---

## Milestone 4: Companion Cloudflare Worker, Gemini Grading Client & Instant Band Report

**Goal:** Build the zero-secrets `/backend-worker` Gemini proxy, wire Ktor networking in Android, and complete the **Instant Band Report Screen** with Mistake Log saving.

### Tasks
1. **Cloudflare Worker (`/backend-worker/src/index.ts`):**
   - Single-file TypeScript Worker accepting `POST /api/grade` with `module`, `prompt`, `response`, and optional metadata (`durationSeconds`, `wordCount`).
   - Enforces lightweight app header check (`X-BandPilot-App`) + basic IP rate limiting (with Cloudflare Rate Limiting binding support + clean local in-memory fallback for `wrangler dev`).
   - Calls Google Gemini Developer API `models/gemini-3.5-flash-lite:generateContent` using secret `env.GEMINI_API_KEY` and strict `generationConfig` (`responseMimeType: "application/json"`, `responseJsonSchema` enforcing exact Section 4 schema).
   - Validates and normalizes returned band scores to `0.0–9.0` in `0.5` increments before returning JSON.
   - Include `wrangler.toml`, `package.json`, `tsconfig.json`, and local verification README snippet.
2. **Android Ktor Client (`GradingApiClient`) & Submission Flow:**
   - Configure `BuildConfig.GRADE_API_BASE_URL` (defaulting to `http://10.0.2.2:8787` in debug builds for local `wrangler dev`, configurable via Gradle property for production Worker URL).
   - Parse strict JSON contract with `kotlinx.serialization`, persist completed `AttemptEntity` into Room, update `freeWritingUsed` / `freeSpeakingUsed` in DataStore, and navigate to `ReportRoute(attemptId)`.
   - Handle offline/timeout/rate-limit errors gracefully with retryable UI state (never lose the user's drafted essay or transcript).
3. **Instant Band Report Screen (`ReportScreen` + `ReportViewModel`):**
   - Hero **Overall Band Score** readout (`0.0–9.0` in `0.5` steps) with `#22C55E` Emerald progress ring/pill.
   - **4 Official Criteria Progress Bars** (contextual label mapping: `Task Achievement` / `Task Response` / `Fluency & Pronunciation`, `Coherence & Cohesion`, `Lexical Resource`, `Grammatical Range & Accuracy`) with expandable or concise 2-sentence examiner critique per criterion.
   - **Top 3 Weaknesses** card & **Examiner Summary** actionable next step card.
   - **Sentence-by-Sentence Upgrades** cards showing `Original` vs. `Band 8+ Rewrite` (`#0F2E1D` / `#22C55E` accent) + `Reason`, each with a `"Save to Mistake Log"` button (and `"Save All"` option) persisting `MistakeLogEntity` to Room with saved state indicator.

### Verification
- Android JVM unit tests using Ktor `MockEngine` verifying strict schema parsing, 0.5-band rounding, error handling, and `AttemptRepository` -> `MistakeLogDao` persistence.
- Local Worker verification via `npx wrangler dev --local` + `curl` test confirming HTTP status codes, header/rate-limit rejection, and schema validation.
- `android run --debug` testing report rendering from seeded/live graded attempt, Mistake Log saving, and `android layout -p` + `android screen capture` inspection.

---

## Milestone 5: RevenueCat Monetization, Paywall `ModalBottomSheet` & End-to-End Verification

**Goal:** Wire RevenueCat Google Play Billing (`exam_pass_lifetime`), build the post-free-mock **Paywall `ModalBottomSheet`** with debug mock toggle and Restore Purchases, and complete full APK + E2E QA.

### Tasks
1. **RevenueCat & Billing Gateway (`data/billing/`):**
   - Configure `Purchases.configure(...)` in `BandPilotApplication` using `BuildConfig.REVENUECAT_PUBLIC_API_KEY` (safe public SDK key).
   - Implement `BillingGateway` querying `exam_pass_lifetime` offering/package (\$19 / Play Store localized price), calling `Purchases.sharedInstance.purchase(...)` for `exam_pass` entitlement, and implementing `restorePurchases(...)`.
   - Implement `BuildConfig.DEBUG` mock-purchase toggle allowing local QA to: (a) simulate purchasing `exam_pass_lifetime`, (b) simulate Restore Purchases, and (c) reset `freeWritingUsed` / `freeSpeakingUsed` + mock entitlement state without Google Play Console setup. Guard all debug controls strictly under `if (BuildConfig.DEBUG)`.
2. **Paywall `ModalBottomSheet` (`PaywallModalBottomSheet`):**
   - Exact headline/value prop: *"Unlock Unlimited AI Mocks, Full Prompt Bank & Band 8+ Rewrites — One-Time Exam Pass (No Monthly Subscription)."*
   - Shows dynamic localized price (or `$19.00` fallback before Play Store sync), primary `#22C55E` Unlock CTA, secondary **Restore Purchases** button (Play Store compliant), clear feedback states (loading, restored, no purchase found, cancelled), and `BuildConfig.DEBUG` mock toggle controls.
   - Enforce gating trigger: launches ONLY after completing & viewing the 1st free Writing or 1st free Speaking report (or when tapping a module whose free test has already been consumed while `exam_pass` is inactive).
3. **Production Hardening & Release Checks:**
   - Add R8 / ProGuard keep rules for `kotlinx.serialization`, Ktor, Room, and RevenueCat; verify `isMinifyEnabled = true` on `release` build type.
   - Audit `edge-to-edge` checklist and Play Policy hygiene (`RECORD_AUDIO` disclosure/runtime check, zero hardcoded secrets).
   - Run full E2E device journey across all 4 screens + Paywall `ModalBottomSheet`.

### Verification
- Full test suite: `./gradlew testDebugUnitTest` (all tests green).
- APK inspection: `./gradlew assembleDebug` + `android analyze app/build/outputs/apk/debug/app-debug.apk`.
- Live Emulator E2E Journey (`android run --debug`, `android layout -p`, `android screen capture`):
  1. Launch -> Home / Exam Hub (verify free mock badge, 0 clutter, 2-tap start).
  2. Complete free Writing mock -> submit -> Instant Band Report -> save upgrade to Mistake Log.
  3. Trigger & inspect `PaywallModalBottomSheet` (verify Restore Purchases + `BuildConfig.DEBUG` mock-purchase unlock).
  4. Verify unlocked state on Home + Saved Mistake Log entry + Speaking Simulator flow.
