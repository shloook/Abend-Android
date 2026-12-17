# BandPilot – Engineering & Architecture Guide (`AGENTS.md`)

This file is the source of truth for building **BandPilot – IELTS Writing & Speaking AI Coach** using Kotlin, Jetpack Compose, Material 3, and **Android CLI** (`android`) inside Antigravity (no Android Studio).

---

## 1. Product Scope & Non-Negotiable Constraints

- **Single-Purpose MVP:** Only **IELTS Academic Writing (Task 1 & Task 2)** and **IELTS Speaking (Part 1, Part 2 Cue Card, Part 3)**. Do not add Reading, Listening, Flashcards, Social Feeds, or Settings bloat.
- **Zero Auth Friction:** No login, onboarding carousel, or signup wall in v1. Users launch directly onto **Home / Exam Hub** and can start their first free mock test in **2 taps**.
- **Strictly 4 Screens + 1 ModalBottomSheet:**
  1. `HomeRoute` — Home / Exam Hub (with segmented toggle for Recent Mocks & Saved Mistake Log)
  2. `WritingRoute` — Timed Writing Simulator
  3. `SpeakingRoute` — Speaking Simulator
  4. `ReportRoute(attemptId)` — Instant Band Report Screen
  5. `PaywallModalBottomSheet` — Material 3 `ModalBottomSheet` (NOT a 5th screen)
- **Paywall Gating Rule:** Never block the user before they complete and view their **1 free Writing mock** or **1 free Speaking mock**. Trigger `PaywallModalBottomSheet` only after completing and viewing a free mock (on dismissing/continuing or attempting another mock in an exhausted module) when the `exam_pass` entitlement is inactive.
- **Zero Secrets in APK:** Never store `GEMINI_API_KEY` or server secrets in Android source, `local.properties`, `BuildConfig`, or git. All AI grading goes through the companion Cloudflare Worker (`/backend-worker`, `POST /api/grade`).
- **Local-First Storage:** All attempts, band score trends, free-mock usage flags, and Mistake Log entries live on-device via Room + DataStore Preferences.

---

## 2. SDK & Build Targets

- **Application ID / Namespace:** `com.bandpilot.app`
- **SDK Levels:** `compileSdk = 36`, `targetSdk = 36` (Android 16), `minSdk = 24`
- **Language / JVM:** 100% Kotlin (AGP 9 built-in Kotlin support), Java 17 bytecode target (`JavaVersion.VERSION_17`), Gradle Kotlin DSL (`*.gradle.kts`) with `gradle/libs.versions.toml` Version Catalog.
- **Build Host Tuning:** Keep Gradle JVM heap conservative (`org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8`) to avoid memory thrashing alongside an ARM64 Android 36 emulator on 8 GB RAM hosts.

---

## 3. Kotlin & Jetpack Compose Architecture Rules

### 3.1 Architecture & State Management
- **Pattern:** Clean MVVM + Unidirectional Data Flow (UDF).
- **Single Activity:** `MainActivity : ComponentActivity` calls `enableEdgeToEdge()` before `setContent`. Manifest declares `android:windowSoftInputMode="adjustResize"` on `MainActivity`.
- **ViewModels & StateFlow:**
  - Every screen (and the paywall controller) exposes an immutable `StateFlow<UiState>` from a `ViewModel` (`androidx.lifecycle.ViewModel`).
  - Collect state in Compose strictly with `collectAsStateWithLifecycle()`.
  - Emit one-off navigation/snackbar/paywall events via `SharedFlow` or explicit consumed event state—never re-trigger navigation on configuration change.
- **Stateless Screen Composables:** Split each screen into `<Name>Route(...)` (wires ViewModel, lifecycle effects, permissions) and `<Name>Screen(state, onAction)` (pure, previewable Compose UI).
- **Lightweight Manual DI (`AppContainer`):** `BandPilotApplication` initializes `AppContainer` holding singletons (`BandPilotDatabase`, `UserPreferencesRepository`, `PromptRepository`, `AttemptRepository`, `GradingApiClient`, `BillingGateway`, `SpeechCaptureController`). Pass dependencies into `ViewModelProvider.Factory` helpers. Avoid Hilt/Dagger boilerplate to preserve fast CLI build cycles.

### 3.2 Compose Navigation (Navigation 3)
- Use **Jetpack Navigation 3** (`androidx.navigation3:navigation3-runtime`, `androidx.navigation3:navigation3-ui`, `androidx.lifecycle:lifecycle-viewmodel-navigation3`), which targets `compileSdk = 36` and requires `minSdk >= 23`.
- Define all destinations as `@Serializable` types implementing `NavKey`:
  - `data object HomeRoute : NavKey`
  - `data class WritingRoute(val promptId: String? = null) : NavKey`
  - `data class SpeakingRoute(val promptId: String? = null) : NavKey`
  - `data class ReportRoute(val attemptId: Long, val showPostFreeMockPaywall: Boolean = false) : NavKey`
- Manage back stack with `rememberNavBackStack(HomeRoute)` and `NavDisplay` configured with `rememberSaveableStateHolderNavEntryDecorator()` and `rememberViewModelStoreNavEntryDecorator()`.
- Guard rapid double-taps on navigation buttons with `dropUnlessResumed` or debounced navigation actions.

### 3.3 Edge-to-Edge, IME & Compose Performance Rules
- **No Double Padding:** Inside `Scaffold`, pass `innerPadding` either to `LazyColumn(contentPadding = innerPadding)` (with `consumeWindowInsets(innerPadding)`) OR to the root content container.
- **IME Safety (Writing & Speaking Editors):** Apply `Modifier.fitInside(WindowInsetsRulers.Ime.current)` (or `consumeWindowInsets(innerPadding).imePadding()` before `verticalScroll`) so the software keyboard never covers the essay editor, live transcript field, or submit CTA.
- **Defer Fast-Changing Reads:** Timer ticks and `SpeechRecognizer` RMS audio-pulse amplitudes must be read inside draw/layout phases (`Canvas`, `drawBehind`, `graphicsLayer { ... }`)—never trigger full-screen recomposition on every RMS callback.
- **Strong Skipping Mode:** Keep UI models as flat Kotlin `data class`es with `val` properties; do **not** wrap collection-bearing UI models in `@Immutable`/`@Stable` or introduce `ImmutableList` wrappers.
- **Tabular Numerals:** Apply `fontFeatureSettings = "tnum"` on countdown timers (`19:42`), word counts (`184 / 250`), and band scores (`6.5`) so digits stay aligned and jitter-free.
- **Accessibility & Testability:** Add clear `contentDescription` and `Modifier.testTag(...)` on key actions, score readouts, and inputs so `android layout` and Compose UI tests can inspect them reliably.

### 3.4 Persistence, Speech, Networking & Monetization Rules
- **Room (`androidx.room` + KSP):**
  - `AttemptEntity`: `id`, `module` (`WRITING_TASK_1`, `WRITING_TASK_2`, `SPEAKING`), `promptId`, `promptTitle`, `responseText`, `wordCount`, `durationSeconds`, `overallBand`, `taskResponseScore`, `taskResponseFeedback`, `coherenceScore`, `coherenceFeedback`, `lexicalScore`, `lexicalFeedback`, `grammarScore`, `grammarFeedback`, `topWeaknessesJson`, `sentenceUpgradesJson`, `examinerSummary`, `createdAtEpochMs`.
  - `MistakeLogEntity`: `id`, `attemptId`, `module`, `criterionLabel`, `originalText`, `upgradedBand8Text`, `reason`, `createdAtEpochMs`.
- **DataStore Preferences:**
  - `freeWritingUsed: Boolean`
  - `freeSpeakingUsed: Boolean`
  - `examPassUnlocked: Boolean`
  - `debugMockPurchaseEnabled: Boolean` (read/mutated ONLY when `BuildConfig.DEBUG` is `true`)
- **Offline Prompt Bank (`assets/prompts/`):**
  - `writing_prompts.json`: 15 realistic IELTS Academic Task 1 & Task 2 prompts (Task 1 prompts include structured tabular/series summaries rendered natively in Compose—no external image dependencies).
  - `speaking_prompts.json`: 15 realistic IELTS Speaking sets (`part1Questions`, `part2CueCard` with topic + bullet points, `part3Questions`).
- **Voice Input (`SpeechRecognizer`):**
  - Handle runtime `android.permission.RECORD_AUDIO` cleanly via `rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission())`.
  - Check `SpeechRecognizer.isRecognitionAvailable(context)`. If unavailable (e.g., emulators lacking speech service) or permission denied, gracefully surface a non-blocking banner and allow editable text input so the Speaking flow remains testable and usable.
  - Stitch partial + final recognition segments across short speech pauses during the 2-minute Part 2 talk, and release `SpeechRecognizer` in `onCleared()`.
- **Networking (Ktor Client + `kotlinx.serialization`):**
  - Use `HttpClient(OkHttp)` (or `Android`) with `ContentNegotiation` (`json(Json { ignoreUnknownKeys = true; explicitNulls = false })`), timeouts (`connectTimeout = 15s`, `requestTimeout = 45s`), and `X-BandPilot-App` header.
  - Inject `HttpClientEngine` so unit tests run deterministically with `ktor-client-mock` (`MockEngine`).
- **Monetization (RevenueCat):**
  - Integrate `com.revenuecat.purchases:purchases` (v9+ for Google Play Billing Client 8+ support).
  - Product ID: `exam_pass_lifetime` (non-consumable one-time purchase, \$19 / localized Play Store price); entitlement ID: `exam_pass`.
  - Expose `BillingGateway` interface with `refreshCustomerInfo()`, `fetchLifetimePackage()`, `purchaseLifetime(activity)`, `restorePurchases()`, plus a `BuildConfig.DEBUG`-gated debug override to toggle `exam_pass` and reset free mock counters locally.

---

## 4. Material 3 "Midnight Academic" & "Oxford Paper" Design Tokens

BandPilot uses the **Midnight Academic** (Dark-First default) design system with an optional **Oxford Paper** Light Mode exposed via `MaterialTheme.colorScheme` and `MaterialTheme.ieltsColors`.

| Token Name | Hex | Role / Usage |
|---|---|---|
| `Indigo500` / `Indigo800` | `#6366F1` / `#3730A3` | Dark / Light `primary` CTA & active accent |
| `Indigo400` | `#818CF8` | Dark `onPrimaryContainer` accent text |
| `Sky400` / `Sky600` | `#38BDF8` / `#0284C7` | Dark / Light `aiGlow` behind focal AI elements |
| `DarkBg` / `LightBg` | `#0B0E14` / `#F8FAFC` | `background` canvas |
| `DarkSurface` / `LightSurface` | `#131720` / `#FFFFFF` | Card `surface` (`16.dp` radius + `1.dp borderSubtle`) |
| `DarkSurfaceElevated` / `LightSurfaceElevated` | `#1B212E` / `#F1F5F9` | `surfaceVariant`, elevated pills & table wells |
| `DarkBorder` / `LightBorder` | `#262E3F` / `#E2E8F0` | `borderSubtle` (`1.dp` hairline card/input borders) |
| `DarkTextPrimary` / `LightTextPrimary` | `#F1F5F9` / `#0F172A` | `onBackground`, `onSurface` |
| `DarkTextSecondary` / `LightTextSecondary` | `#94A3B8` / `#475569` | `onSurfaceVariant` |
| `DarkTextMuted` / `LightTextMuted` | `#64748B` / `#94A3B8` | `textMuted` |
| `EmeraldDark` / `EmeraldLight` | `#34D399` / `#059669` | `bandHigh` (`>= 7.5`) / Vocab upgrade (`14%` tint) |
| `AmberDark` / `AmberLight` | `#FBBF24` / `#D97706` | `bandMid` (`6.0..7.4`) / Cohesion & timer (`14%` tint) |
| `RoseDark` / `RoseLight` | `#FB7185` / `#E11D48` | `bandLow` (`< 6.0`) / Grammar error (`14%` tint) |

### Shape & Spacing Scale
- Screen horizontal padding: `16.dp`
- Section vertical spacing: `16.dp`–`20.dp`
- Card internal padding: `16.dp`
- Card corner radius: `16.dp` (1.dp `SubtleBorder` stroke)
- Primary button / input corner radius: `12.dp`, minimum height `48.dp`
- `ModalBottomSheet` top corner radius: `24.dp` (`CardSurface` background)

---

## 5. AI Grading JSON Contract (`/backend-worker` <-> Android App)

All grading responses from `POST /api/grade` MUST conform strictly to this schema (scores in `[0.0, 9.0]` rounded to `0.5` steps):

```json
{
  "overall_band": 6.5,
  "criteria": {
    "task_response": { "score": 6.5, "feedback": "Concise 2-sentence critique" },
    "coherence_cohesion": { "score": 6.5, "feedback": "..." },
    "lexical_resource": { "score": 6.0, "feedback": "..." },
    "grammar_accuracy": { "score": 6.5, "feedback": "..." }
  },
  "top_3_weaknesses": ["...", "...", "..."],
  "sentence_upgrades": [
    { "original": "...", "upgraded_band_8": "...", "reason": "..." }
  ],
  "examiner_summary": "Actionable next step for the student."
}
```

- **UI Criterion Mapping:**
  - Writing Task 1 -> `task_response` displays as **Task Achievement**
  - Writing Task 2 -> `task_response` displays as **Task Response**
  - Speaking -> `task_response` displays as **Fluency & Pronunciation**
  - All modules -> `coherence_cohesion` (**Coherence & Cohesion**), `lexical_resource` (**Lexical Resource**), `grammar_accuracy` (**Grammatical Range & Accuracy**).

---

## 6. Repository Folder Structure

```text
bandpilot-android/
├── AGENTS.md
├── implementation_plan.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   └── libs.versions.toml
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── assets/prompts/
│       │   │   ├── writing_prompts.json
│       │   │   └── speaking_prompts.json
│       │   ├── res/
│       │   └── java/com/bandpilot/app/
│       │       ├── BandPilotApplication.kt
│       │       ├── MainActivity.kt
│       │       ├── di/AppContainer.kt
│       │       ├── data/
│       │       │   ├── billing/       # BillingGateway, RevenueCatBillingGateway, DebugBillingManager
│       │       │   ├── local/         # Room DB, DAOs, Entities, DataStore UserPreferencesRepository
│       │       │   ├── prompts/       # Prompt models & AssetPromptRepository
│       │       │   └── remote/        # GradeRequest/GradeResponse DTOs & Ktor GradingApiClient
│       │       ├── speech/            # SpeechCaptureController & audio RMS state
│       │       └── ui/
│       │           ├── theme/         # Color.kt, Type.kt, Shape.kt, Theme.kt
│       │           ├── navigation/    # NavKeys & BandPilotNavHost (NavDisplay)
│       │           ├── components/    # BandScoreBadge, CriterionBar, CountdownPill, AudioPulseVisualizer
│       │           ├── home/          # HomeRoute, HomeScreen, HomeViewModel
│       │           ├── writing/       # WritingRoute, WritingScreen, WritingViewModel
│       │           ├── speaking/      # SpeakingRoute, SpeakingScreen, SpeakingViewModel
│       │           ├── report/        # ReportRoute, ReportScreen, ReportViewModel
│       │           └── paywall/       # PaywallModalBottomSheet, PaywallViewModel
│       ├── test/java/com/bandpilot/app/        # JVM unit tests (ViewModels, Repos, JSON, Timers, WordCounter)
│       └── androidTest/java/com/bandpilot/app/ # Compose UI & Room instrumented tests
└── backend-worker/
    ├── package.json
    ├── tsconfig.json
    ├── wrangler.toml
    └── src/
        └── index.ts                   # Single-file Cloudflare Worker proxy (POST /api/grade -> Gemini 3.5 Flash-Lite)
```

---

## 7. Android CLI & Verification Commands

Every milestone must be verified via command line using `android` CLI + Gradle + Wrangler (never rely on Android Studio):

### Environment & SDK Management
```bash
android info
android sdk list --all
android sdk install "platforms/android-36" "build-tools/36.0.0" "platform-tools" "emulator" "system-images/android-36/google_apis_playstore/arm64-v8a"
```

### Project Creation & Build Verification
```bash
android create empty-activity \
  --name="BandPilot" \
  --application-id=com.bandpilot.app \
  --namespace=com.bandpilot.app \
  --min-sdk=24 \
  --output=. \
  --force

./gradlew testDebugUnitTest
./gradlew assembleDebug
android analyze app/build/outputs/apk/debug/app-debug.apk
```

### Emulator, Deployment & Visual Hierarchy Verification
```bash
android emulator list
android emulator create phone
android emulator start bandpilot_api36

android run --apks=app/build/outputs/apk/debug/app-debug.apk
android layout -p
android screen capture -o verification/screen.png
android preview render
```

### Interactive UI Journey Commands
```bash
# Tap or type against live emulator using `android input` selectors or coordinates from `android layout -p`
android input tap "text=Start Writing Mock"
android input tap "desc=Pause timer"
adb shell input text "Sample%sIELTS%sresponse"
```

### Companion Cloudflare Worker Verification
```bash
cd backend-worker
npm install
npx wrangler dev --local --port 8787
curl -sS -X POST http://127.0.0.1:8787/api/grade \
  -H "Content-Type: application/json" \
  -H "X-BandPilot-App: bandpilot-android/1.0" \
  -d '{"module":"WRITING_TASK_2","prompt":"...","response":"..."}'
```
