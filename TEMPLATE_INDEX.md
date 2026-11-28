# TEMPLATE_INDEX — Android Template & Snippet Catalog

> **For CLI AI agents:** start with [`AGENTS.md`](AGENTS.md) (whole-project summary). This file maps every reusable feature to its files, Gradle
> dependencies, manifest entries, and a one-line usage. To reuse a feature in another project:
> 1. Copy the listed file(s), then change the `package` line to fit the target project.
> 2. Add the listed `libs.versions.toml` keys (copy from `gradle/libs.versions.toml`) and the
>    `implementation(libs.…)` lines (copy from `app/build.gradle.kts`).
> 3. Add the listed manifest permissions/components.
> 4. Run `scripts/validate.sh --fast` to confirm it compiles.

**Stack:** Kotlin 2.1 · Jetpack Compose (Material 3, BOM 2024.12.01) · Navigation Compose 2.8 (type-safe) ·
Ktor 3.0 (client + server, CIO) · kotlinx.serialization · Room 2.6 + KSP · Coroutines/StateFlow ·
`minSdk 34` / `targetSdk 35` / `compileSdk 35` · AGP 8.7.3 · Gradle 8.11.1 · JDK 17+.

Base package: `com.example.template` → source root `app/src/main/java/com/example/template/` (abbreviated `…/` below).

---

## Directory tree

```
android-app-template/
├── TEMPLATE_INDEX.md                  ← you are here
├── PROMPT.md                          ← original spec
├── build.gradle.kts                   ← root: plugin declarations only
├── settings.gradle.kts                ← repositories + :app module
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml             ← version catalog (ALL dependency versions)
│   └── wrapper/                       ← Gradle 8.11.1 wrapper (checksum-verified)
├── gradlew / gradlew.bat
├── scripts/
│   ├── validate.sh                    ← compile / lint / unit tests, PASS-FAIL summary
│   └── build.sh                       ← debug + release APKs → dist/
├── .vscode/tasks.json                 ← VS Code tasks for the scripts
├── .github/workflows/android-build.yml
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/
        │   │   ├── xml/network_security_config.xml
        │   │   ├── drawable/ (ic_notification, launcher layers)
        │   │   ├── mipmap-anydpi/ic_launcher.xml
        │   │   └── values/ , values-night/ (strings, window themes)
        │   └── java/com/example/template/
        │       ├── core/
        │       │   ├── ui/
        │       │   │   ├── theme/Theme.kt                 ← AppTheme (M3, light/dark, dynamic color)
        │       │   │   ├── dynamic/UiSchema.kt            ← UiNode sealed schema, Validators, DSL
        │       │   │   ├── dynamic/DynamicRenderer.kt     ← DynamicScreen + DynamicFormState
        │       │   │   ├── components/UiStateView.kt      ← Loading/Success/Error renderer, SectionHeader
        │       │   │   └── showcase/ComponentShowcase.kt  ← dialogs, sheets, snackbars, hoisting, menus
        │       │   ├── network/
        │       │   │   ├── UiState.kt                     ← UiState + Result helpers (resultOf, toUiState)
        │       │   │   ├── ApiClient.kt                   ← Ktor GET/POST → Result<T>
        │       │   │   ├── JsonRpcClient.kt               ← generic JSON-RPC 2.0
        │       │   │   ├── OpenWrtUbusClient.kt           ← OpenWrt /ubus login + call
        │       │   │   └── NetworkUtils.kt                ← device LAN IPs, online check
        │       │   ├── webhook/
        │       │   │   ├── WebhookPayload.kt              ← payload / response / event models
        │       │   │   ├── LocalWebhookServer.kt          ← embedded Ktor CIO server (POST /webhook)
        │       │   │   ├── RemoteEventListener.kt         ← ntfy SSE + WebSocket flows w/ reconnect
        │       │   │   └── WebhookService.kt              ← Android 14 foreground service (specialUse)
        │       │   ├── notifications/
        │       │   │   ├── NotificationHelper.kt          ← channels, alerts, FGS notification
        │       │   │   └── NotificationPermission.kt      ← POST_NOTIFICATIONS state for Compose
        │       │   └── database/
        │       │       ├── AppDatabase.kt
        │       │       ├── entity/WebhookLogEntity.kt, entity/RouterRuleEntity.kt
        │       │       ├── dao/WebhookLogDao.kt, dao/RouterRuleDao.kt
        │       │       └── repository/WebhookLogRepository.kt, repository/RouterRuleRepository.kt
        │       └── demo/
        │           ├── TemplateApp.kt                     ← Application + manual DI + webhook→Room glue
        │           ├── MainActivity.kt
        │           ├── navigation/AppNavHost.kt           ← type-safe routes
        │           ├── components/DemoScaffold.kt
        │           └── screens/ Home, DynamicUiDemo, Showcase, NetworkDemo, WebhookDemo, DatabaseDemo
        └── test/java/com/example/template/               ← JVM unit tests (no device needed)
            ├── core/ui/dynamic/UiSchemaTest.kt
            ├── core/network/JsonRpcClientTest.kt          ← Ktor MockEngine
            └── core/webhook/WebhookParsingTest.kt
```

---

## Feature catalog

| Feature | File path(s) | `libs.versions.toml` keys | Manifest requirements | 1-line usage |
|---|---|---|---|---|
| **M3 theme** (light/dark/dynamic) | `…/core/ui/theme/Theme.kt` | `androidx-compose-bom`, `androidx-compose-material3` | – | `setContent { AppTheme { App() } }` |
| **Dynamic UI schema + DSL** | `…/core/ui/dynamic/UiSchema.kt` | none (pure Kotlin) | – | `val s = uiSchema { input("mac","MAC", validators = listOf(Validator.MacAddress)); button("Save","save", submitsForm = true) }` |
| **Dynamic UI renderer** | `…/core/ui/dynamic/DynamicRenderer.kt` (+ `UiSchema.kt`) | `androidx-compose-bom`, `androidx-compose-material3`, `androidx-compose-ui` | – | `DynamicScreen(s) { actionId, values -> vm.onAction(actionId, values) }` |
| **Form validators** | `…/core/ui/dynamic/UiSchema.kt` (`Validator`) | none | – | `Validator.Ipv4.validate("10.0.0.1") // null = valid` |
| **UiState renderer** | `…/core/ui/components/UiStateView.kt` (+ `core/network/UiState.kt`) | `androidx-compose-material3` | – | `UiStateView(state, onRetry = vm::load) { data -> Text(data.name) }` |
| **Component showcase** (dialog, bottom sheet, snackbar, state hoisting, chips, menus) | `…/core/ui/showcase/ComponentShowcase.kt` | `androidx-compose-material3`, `androidx-compose-material-icons-core` | – | `ComponentShowcase(snackbarHostState)` |
| **UiState / Result helpers** | `…/core/network/UiState.kt` | `kotlinx-coroutines-android` | – | `_state.value = api.get<Todo>("todos/1").toUiState()` |
| **HTTP client** (GET/POST → `Result<T>`) | `…/core/network/ApiClient.kt` (+ `UiState.kt`) | `ktor-client-core`, `ktor-client-cio`, `ktor-client-content-negotiation`, `ktor-client-logging`, `ktor-serialization-kotlinx-json`, `kotlinx-serialization-json`; plugin `kotlin-serialization` | `INTERNET` | `val todo: Result<Todo> = ApiClient("https://api.example.com").get("todos/1")` |
| **JSON-RPC 2.0 client** | `…/core/network/JsonRpcClient.kt` (+ `ApiClient.kt`, `UiState.kt`) | same as HTTP client | `INTERNET` | `JsonRpcClient(api, "https://host/rpc") { mapOf("Authorization" to "Bearer $t") }.call("method", params)` |
| **OpenWrt ubus client** | `…/core/network/OpenWrtUbusClient.kt` (+ JSON-RPC files) | same as HTTP client | `INTERNET`; cleartext for router IP in `network_security_config.xml` | `ubus.login("root", pw); ubus.call("system", "board")` |
| **LAN cleartext policy** | `app/src/main/res/xml/network_security_config.xml` | – | `android:networkSecurityConfig="@xml/network_security_config"` on `<application>` | Add `<domain>192.168.50.1</domain>` for your device |
| **Device LAN IP** | `…/core/network/NetworkUtils.kt` | – | `ACCESS_NETWORK_STATE` | `NetworkUtils.localIpv4Addresses(context) // ["192.168.1.42"]` |
| **Embedded webhook server** | `…/core/webhook/LocalWebhookServer.kt` (+ `WebhookPayload.kt`) | `ktor-server-core`, `ktor-server-cio`, `ktor-server-content-negotiation`, `ktor-server-cors`, `ktor-serialization-kotlinx-json`; packaging excludes from `app/build.gradle.kts` | `INTERNET` | `LocalWebhookServer(8080, "secret") { p, raw -> notify(p) }.start()` |
| **Remote listener** (ntfy SSE / WebSocket, auto-reconnect) | `…/core/webhook/RemoteEventListener.kt` (+ `WebhookPayload.kt`) | `ktor-client-core`, `ktor-client-cio`, `kotlinx-serialization-json` | `INTERNET` | `RemoteEventListener().ntfyEvents("https://ntfy.sh/topic").collect { notify(it.payload) }` |
| **Webhook foreground service** | `…/core/webhook/WebhookService.kt` (+ all webhook files, `NotificationHelper.kt`) | all webhook + notification keys | `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`, `INTERNET`; `<service android:foregroundServiceType="specialUse">` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` | `WebhookService.start(context, port = 8080, ntfyTopicUrl = url)` |
| **Notification channels / alerts** | `…/core/notifications/NotificationHelper.kt` | `androidx-core-ktx` | `POST_NOTIFICATIONS` | `NotificationHelper(ctx, R.drawable.ic_notification).showAlert("Title", "Body")` |
| **Notification permission (Compose)** | `…/core/notifications/NotificationPermission.kt` | `androidx-activity-compose`, `androidx-lifecycle-runtime-compose`, `androidx-core-ktx` | `POST_NOTIFICATIONS` | `val p = rememberNotificationPermissionState(); if (!p.isGranted) Button(p::request) { Text("Allow") }` |
| **Room database** | `…/core/database/AppDatabase.kt`, `entity/*`, `dao/*` | `androidx-room-runtime`, `androidx-room-ktx`, `androidx-room-compiler` (via `ksp(...)`); plugin `ksp`; `ksp { arg("room.schemaLocation", …) }` | – | `val db = AppDatabase.getInstance(context)` |
| **Webhook log table** | `…/core/database/entity/WebhookLogEntity.kt`, `dao/WebhookLogDao.kt`, `repository/WebhookLogRepository.kt` | Room keys | – | `repo.recentLogs.collectAsStateWithLifecycle(emptyList())` |
| **Router rule table (CRUD)** | `…/core/database/entity/RouterRuleEntity.kt`, `dao/RouterRuleDao.kt`, `repository/RouterRuleRepository.kt` | Room keys | – | `repo.addOrReplace("TV", "aa:bb:cc:dd:ee:ff", blockMinutes = 60)` |
| **Type-safe navigation** | `…/demo/navigation/AppNavHost.kt` | `androidx-navigation-compose`, plugin `kotlin-serialization` | – | `navController.navigate(DatabaseRoute)` |
| **ViewModel + StateFlow + factory** | `…/demo/screens/NetworkDemoScreen.kt` (pattern) | `androidx-lifecycle-viewmodel-compose`, `androidx-lifecycle-runtime-compose` | – | `val vm: NetworkViewModel = viewModel(factory = NetworkViewModel.Factory)` |
| **Manual DI container** | `…/demo/TemplateApp.kt` | – | `android:name=".demo.TemplateApp"` on `<application>` | `(context.applicationContext as TemplateApp).apiClient` |
| **Validation script** | `scripts/validate.sh` | – | – | `scripts/validate.sh --fast` |
| **Build script** | `scripts/build.sh` | – | – | `KEYSTORE_PATH=… scripts/build.sh` |
| **CI** | `.github/workflows/android-build.yml` | – | – | push to `main` or "Run workflow" |

### Internal dependencies between `core/` files

```
ui/dynamic/DynamicRenderer ──► ui/dynamic/UiSchema
ui/components/UiStateView  ──► network/UiState
network/ApiClient          ──► network/UiState (resultOf)
network/JsonRpcClient      ──► network/ApiClient
network/OpenWrtUbusClient  ──► network/JsonRpcClient
webhook/LocalWebhookServer ──► webhook/WebhookPayload
webhook/RemoteEventListener──► webhook/WebhookPayload
webhook/WebhookService     ──► webhook/*, notifications/NotificationHelper
database/repository/*      ──► database/dao/*, database/entity/*
notifications/*, ui/theme, ui/showcase, network/NetworkUtils ──► (standalone)
```
`core/webhook` never touches `core/database`: `demo/TemplateApp` collects `WebhookService.events` and
writes them to Room. Copy that ~10-line collector if you want persistence.

---

## Legacy → modern cheat sheet

| Java/XML era | This template |
|---|---|
| `RecyclerView` + Adapter + ViewHolder | `LazyColumn` / `LazyRow` with `items(list, key = { it.id })` |
| XML layouts + `findViewById` / ViewBinding | `@Composable` functions |
| `LiveData` + `observe(owner)` | `StateFlow` + `collectAsStateWithLifecycle()` |
| `AsyncTask` / `Executor` / RxJava | Coroutines: `viewModelScope.launch {}` / `suspend fun` |
| Retrofit + OkHttp + Gson | Ktor client + kotlinx.serialization (`ApiClient`) |
| `SQLiteOpenHelper` / Cursor | Room `@Entity` / `@Dao` / `Flow` |
| kapt | KSP |
| `nav_graph.xml` + Safe Args | `@Serializable` route objects + `composable<Route>` |
| `onRequestPermissionsResult` | `rememberLauncherForActivityResult(RequestPermission())` |
| `onSaveInstanceState` | `rememberSaveable` / ViewModel |
| `AlertDialog.Builder` / `BottomSheetDialogFragment` | `AlertDialog {}` / `ModalBottomSheet {}` composables |
| `styles.xml` theme attrs | `MaterialTheme(colorScheme, typography)` in `Theme.kt` |

---

## Setup & commands (VS Code / terminal, no Android Studio)

Prerequisites: **JDK 17–23** (`JAVA_HOME`), **Android SDK** with `platforms;android-35` and
`build-tools;35.0.0` (`ANDROID_HOME`, or `sdk.dir=` in `local.properties`), and Git Bash on Windows.

```bash
# Command-line SDK install (once):  https://developer.android.com/studio#command-line-tools-only
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"

scripts/validate.sh --fast      # ~compile only: fastest feedback loop for agents
scripts/validate.sh             # compile + lint + unit tests (what CI runs)
scripts/build.sh                # APKs → dist/
./gradlew installDebug          # install on a connected device / emulator
```

### Trying the webhook end-to-end
1. Open **Webhooks & notifications** → allow notifications → **Start**.
2. The screen shows `POST http://<phone-ip>:8080/webhook`. From any LAN machine:
   `curl -X POST -H "Content-Type: application/json" -d '{"title":"Hi","message":"From curl"}' http://<phone-ip>:8080/webhook`
3. Off-LAN: enter `https://ntfy.sh/<random-topic>` and restart, then `curl -d "hello" ntfy.sh/<random-topic>`.

### Customising
- **Package / app id:** change `namespace` + `applicationId` in `app/build.gradle.kts`, move the source folders,
  and update `package` lines (and the `adb shell am start` task in `.vscode/tasks.json`).
- **Cleartext hosts:** edit `res/xml/network_security_config.xml` (exact IPs only — no CIDR support in Android).
- **Database changes:** bump `version` in `AppDatabase`, add a `Migration`; schema JSON lands in `app/schemas/`.
