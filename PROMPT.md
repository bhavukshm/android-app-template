Act as a Senior Android Engineer. Create a modular, reusable Android **template & snippet reference project** in **Kotlin** and **Jetpack Compose (Material 3)** targeting **Android 14+ (`minSdk = 34`, `targetSdk = 35`)**.

### Core Purpose & Constraints

1. **Built for Reuse & CLI AI Agents:** This is NOT a monolithic app. I will point CLI AI coding tools (like Claude Code) to this repository to scaffold _new_ projects. Therefore, every utility, composable, and service must be **loosely coupled and self-contained** so individual files can be copied into other projects with minimal refactoring.
2. **Transitioning from Java/XML:** I last did Android development 4–5 years ago in Java/XML. **Every class, composable, method, and snippet must include clear, concise inline comments** explaining _what_ it does and, where helpful, how it maps to legacy Android concepts (e.g., `LazyColumn` vs `RecyclerView`, `StateFlow` vs `LiveData`).
3. **VS Code & CLI-First Workflow:** I will edit and validate this project in VS Code via the terminal, not Android Studio.

### 1. Project Architecture & Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3 (Light/Dark mode), Navigation Compose.
- **Package Structure (Copy-Paste Friendly):**
  - `core/ui/` — Reusable Compose components & local dynamic layout engine
  - `core/network/` — Ktor HTTP client & OpenWrt JSON-RPC helper
  - `core/webhook/` — Local Ktor HTTP server & remote SSE/WebSocket listener
  - `core/notifications/` — Notification channels & Android 14+ permission helper
  - `core/database/` — Room database, DAOs, entities, and repository
  - `demo/` — A lightweight showcase app wiring all `core/` modules together so the template compiles and runs out of the box
- **Networking:** Ktor Client (CIO engine) + `kotlinx.serialization` for JSON.
- **Local Database:** Room (SQLite) with KSP (Kotlin Symbol Processing).
- **Concurrency:** Kotlin Coroutines & `StateFlow`.

### 2. Required Modules & Snippets

#### A. Local-Driven Dynamic UI Engine & Component Showcase (`core/ui/`)

- Create a **local Kotlin-driven UI schema** (sealed classes/data classes, zero network dependency) that dynamically renders layouts at runtime: vertical/horizontal scrollers (`LazyColumn`/`LazyRow`), cards, buttons with action callbacks, toggle switches, and validated form inputs (`OutlinedTextField`).
- Include a **Component Showcase** demonstrating common Compose patterns (dialogs, bottom sheets, snackbars, state hoisting).

#### B. Networking: Internet, LAN & OpenWrt JSON-RPC (`core/network/`)

- Configure `network_security_config.xml` to allow cleartext HTTP traffic to local LAN IPs (`192.168.x.x`, `10.x.x.x`) while keeping HTTPS enforced for public internet.
- Provide a reusable `ApiClient` with:
  - Standard `GET`/`POST` helpers wrapped in a `Result<T>` / `UiState` pattern (Loading, Success, Error).
  - A **JSON-RPC 2.0 helper** (structured for OpenWrt's `/ubus` endpoint) with customizable headers/auth tokens.

#### C. Dual-Mode Webhook / Event Listener (`core/webhook/`)

- **Local HTTP Webhook Server (LAN):** An embedded **Ktor CIO server** running inside an Android 14-compliant **Foreground Service** (properly declared with `foregroundServiceType` in `AndroidManifest.xml`). Exposes `POST /webhook` accepting JSON payloads (e.g., `{ "title": "...", "message": "..." }` from a Tampermonkey script) to trigger local notifications.
- **Remote Event Listener (Internet):** A lightweight **SSE (Server-Sent Events) / WebSocket client** snippet inside the service that subscribes to a remote endpoint (such as an `ntfy` topic or custom server) so notifications work across different networks.

#### D. Notifications Helper (`core/notifications/`)

- A reusable `NotificationHelper` class with pre-configured Notification Channels (High-Priority Alerts, Background Service).
- Clean Android 14+ runtime permission handling for `POST_NOTIFICATIONS` inside Compose.

#### E. Room Database (`core/database/`)

- Full Room setup (`@Entity`, `@Dao`, `@Database`, `Repository`) using `Flow` for reactive UI updates.
- Include two starter tables:
  1. `WebhookLogEntity` — saves incoming webhook/Slack notifications with timestamps.
  2. `RouterRuleEntity` — starter schema (device name, MAC address, block duration/expiry) to demonstrate CRUD operations and prepare for an OpenWrt management app.

### 3. VS Code Validation, Build Scripts & GitHub Actions

- **Validation Script (`scripts/validate.sh`):** A Bash script for VS Code and CLI AI agents to verify code correctness without building a full APK:
  - Supports `--fast` mode: runs `./gradlew compileDebugKotlin` (quick syntax, type, and Compose compiler check).
  - Default mode: runs `./gradlew compileDebugKotlin lintDebug testDebugUnitTest` to catch compiler errors, Android Lint issues (like missing permissions/API mismatches), and unit test failures.
  - Exits with a clear Pass/Fail summary and non-zero exit code on failure.
- **VS Code Tasks (`.vscode/tasks.json`):** Pre-configured tasks to run `validate.sh --fast`, `validate.sh`, and `build.sh` directly from VS Code.
- **Local Build Script (`scripts/build.sh`):** Runs `./gradlew assembleDebug` and `assembleRelease`, checks for signing environment variables, and copies/renames output APKs into `dist/`.
- **GitHub Actions (`.github/workflows/android-build.yml`):**
  - Triggers on push to `main` and `workflow_dispatch`.
  - Sets up JDK 17 + Gradle caching, runs `validate.sh`, builds Debug & Release APKs, decodes Base64 release keystore from GitHub Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`), and uploads both APKs as artifacts.

### 4. AI-Agent Reference Catalog (`TEMPLATE_INDEX.md`)

- Create a root `TEMPLATE_INDEX.md` designed for CLI AI tools. It must include a structured table mapping each reusable feature to:
  - Exact file path(s)
  - Required Gradle dependencies (`libs.versions.toml` keys)
  - Required `AndroidManifest.xml` permissions/services
  - A 1-line usage example

### 5. Output Format

1. Start with the complete **directory tree**.
2. Provide `TEMPLATE_INDEX.md`, `libs.versions.toml`, `build.gradle.kts` (project & app), and `AndroidManifest.xml`.
3. Provide the complete, heavily commented Kotlin source files for `core/` and `demo/`.
4. Provide `scripts/validate.sh`, `scripts/build.sh`, `.vscode/tasks.json`, and `.github/workflows/android-build.yml`.
