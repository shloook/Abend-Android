# Abend — IELTS Writing & Speaking AI Coach

Abend (package identifier `com.bandpilot.app`, preserved for Play Store continuity) is a Jetpack Compose Android application paired with a TypeScript/Node **Backend-for-Frontend (`backend/`)** that manages mutually exclusive authentication (Email, Google OAuth, or Phone OTP), post-sign-in account recovery linking, persistent user accounts & session restoration, IELTS prompt delivery, band progression, digital awards, and Gemini AI grading.

## Repository Structure

```text
bandpilot-android/
├── app/                     # Android app (Kotlin, Jetpack Compose, Material 3, Navigation 3, Room, Ktor)
├── backend/                 # BFF API server (Hono, node:sqlite, Gemini AI grading, MFA auth, Dockerfile)
├── backend-worker/          # Legacy standalone Cloudflare Worker proxy
├── gradle/                  # Gradle wrapper & Version Catalog (libs.versions.toml)
├── .github/workflows/       # GitHub Actions CI for Backend BFF (bff-ci.yml) & Android (android-ci.yml)
├── AGENTS.md                # Architecture & coding conventions
└── implementation_plan.md   # Feature roadmap & verification notes
```

## Security & Secrets Hygiene

- **Zero secrets in the Android APK:** `GEMINI_API_KEY`, OAuth secrets, SMS/Email provider keys, and signing secrets (`BFF_SESSION_SECRET`) remain strictly on the server inside `backend/.env` (never committed).
- **HTTPS enforced in Release:** Release builds disable cleartext HTTP via `app/src/main/res/xml/network_security_config.xml`; debug builds permit localhost/emulator loopbacks (`10.0.2.2`, `127.0.0.1`) via `app/src/debug/res/xml/network_security_config.xml`.

## Running Locally

### 1. Backend-for-Frontend (`backend/`)

Requires **Node.js >= 22.12** (uses built-in `node:sqlite` and `--experimental-strip-types`).

```bash
cd backend
cp .env.example .env
# Set GEMINI_API_KEY (required for live AI grading) and BFF_SESSION_SECRET
npm install
npm run typecheck
npm test
npm start
```

### 2. Android App (`app/`)

Targets `compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`, JVM 17.

```bash
./gradlew testDebugUnitTest assembleDebug --no-daemon
```

To point the Android build to a deployed BFF server instead of the Android emulator host (`http://10.0.2.2:8787`):

```bash
./gradlew assembleDebug -PBANDPILOT_BFF_BASE_URL=https://your-bff-host.example.com
```
