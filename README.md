# Android App Template (Kotlin · Jetpack Compose · Material 3)

A reusable **template and snippet reference** for Android 14+ apps. Each feature under `core/` is a
small, self-contained set of files that you can copy into a new project. A small **demo app**
(`demo/`) connects all of them, so the template builds and runs as-is.

> Coming from Java/XML? Every file has comments that compare the new APIs with the old ones
> (`LazyColumn` ↔ `RecyclerView`, `StateFlow` ↔ `LiveData`, and so on). The
> [Legacy → modern cheat sheet](#legacy--modern-cheat-sheet) at the bottom summarises them.

| | |
|---|---|
| Language / UI | Kotlin 2.1, Jetpack Compose, Material 3 (light/dark + dynamic colour) |
| Navigation | Navigation Compose 2.8 (type-safe `@Serializable` routes) |
| Networking | Ktor 3.0 client (CIO) + kotlinx.serialization |
| Local server | Ktor 3.0 server (CIO), running inside a foreground service |
| Database | Room 2.6 + KSP |
| Concurrency | Coroutines, `StateFlow`, `Flow` |
| SDK levels | `minSdk 34` (Android 14), `targetSdk 35`, `compileSdk 35` |
| Build | AGP 8.7.3, Gradle 8.11.1 (wrapper included), JDK 17–23 |

---

## Contents

1. [Getting started](#getting-started)
2. [Project layout](#project-layout)
3. [Components](#components)
   - [UI: Theme](#1-theme--coreuithemethemekt)
   - [UI: Dynamic UI engine](#2-dynamic-ui-engine--coreuidynamic)
   - [UI: UiStateView & SectionHeader](#3-uistateview--sectionheader--coreuicomponentsuistateviewkt)
   - [UI: Component showcase](#4-component-showcase--coreuishowcasecomponentshowcasekt)
   - [Network: UiState & Result helpers](#5-uistate--result-helpers--corenetworkuistatekt)
   - [Network: ApiClient](#6-apiclient--corenetworkapiclientkt)
   - [Network: JSON-RPC client](#7-json-rpc-20-client--corenetworkjsonrpcclientkt)
   - [Network: OpenWrt ubus client](#8-openwrt-ubus-client--corenetworkopenwrtubusclientkt)
   - [Network: Cleartext / LAN policy](#9-cleartext-lan-policy--resxmlnetwork_security_configxml)
   - [Network: NetworkUtils](#10-networkutils--corenetworknetworkutilskt)
   - [Webhook: LocalWebhookServer](#11-localwebhookserver--corewebhooklocalwebhookserverkt)
   - [Webhook: RemoteEventListener](#12-remoteeventlistener--corewebhookremoteeventlistenerkt)
   - [Webhook: WebhookService](#13-webhookservice--corewebhookwebhookservicekt)
   - [Notifications: NotificationHelper](#14-notificationhelper--corenotificationsnotificationhelperkt)
   - [Notifications: Permission in Compose](#15-notification-permission--corenotificationsnotificationpermissionkt)
   - [Database: Room](#16-room-database--coredatabase)
   - [Demo app](#17-demo-app--demo)
4. [Scripts, VS Code & CI](#scripts-vs-code--ci)
5. [Copying a component into another project](#copying-a-component-into-another-project)
6. [Customising the template](#customising-the-template)
7. [Troubleshooting](#troubleshooting)
8. [Legacy → modern cheat sheet](#legacy--modern-cheat-sheet)

Related docs: [`TEMPLATE_INDEX.md`](TEMPLATE_INDEX.md) (feature → files/deps/manifest table) ·
[`AGENTS.md`](AGENTS.md) (single-file project summary for AI coding agents).

---

## Getting started

You don't need Android Studio. Everything runs from a terminal or VS Code.

### Prerequisites

1. **JDK 17–23.** Set `JAVA_HOME` to it. JDK 8 is too old, and Gradle 8.11 can't run on JDK 24+.
2. **Android SDK** (command-line tools only):
   ```bash
   # Download "Command line tools only": https://developer.android.com/studio#command-line-tools-only
   sdkmanager --licenses
   sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
   ```
   Then either set `ANDROID_HOME=/path/to/sdk`, or create `local.properties` in the repo root:
   ```properties
   sdk.dir=C\:\\Users\\you\\Android\\Sdk
   ```
3. **Windows:** install Git for Windows. The scripts and VS Code tasks use Git Bash.

### First run

```bash
scripts/validate.sh --fast     # compile only (quickest check)
scripts/validate.sh            # compile + Android Lint + unit tests
./gradlew installDebug         # install on a connected phone/emulator (USB debugging on)
scripts/build.sh               # debug + release APKs → dist/
```

---

## Project layout

```
app/src/main/java/com/example/template/
├── core/                 ← reusable, copy-paste-friendly code
│   ├── ui/               theme, dynamic UI engine, shared components, showcase
│   ├── network/          ApiClient, UiState, JSON-RPC, OpenWrt ubus, NetworkUtils
│   ├── webhook/          local Ktor server, remote SSE/WebSocket listener, foreground service
│   ├── notifications/    channels + alerts, POST_NOTIFICATIONS permission for Compose
│   └── database/         Room DB, entities, DAOs, repositories
└── demo/                 ← showcase app that connects the core pieces (Application, Activity, screens)
app/src/test/...          ← JVM unit tests (no device needed)
app/src/main/res/xml/network_security_config.xml  ← cleartext-HTTP policy for LAN
scripts/                  ← validate.sh, build.sh
.vscode/tasks.json        ← VS Code tasks
.github/workflows/        ← CI: validate + build + upload APKs
```

`core/*` are **Kotlin packages inside a single `:app` module**, not separate Gradle modules, so you
can copy a folder without editing any Gradle module setup.

---

## Components

Paths below are relative to `app/src/main/java/com/example/template/`.

### 1. Theme — `core/ui/theme/Theme.kt`

`AppTheme` wraps your UI in Material 3 with light/dark mode and **dynamic colour** (colours taken
from the wallpaper; always available because minSdk is 34).

```kotlin
setContent {
    AppTheme {                       // follows system dark mode, dynamic colour on
        MyScreen()
    }
}
AppTheme(darkTheme = true, dynamicColor = false) { ... }   // force brand colours, dark
```

- Brand colours: edit `LightColors` / `DarkColors` at the bottom of the file.
- Read theme values with `MaterialTheme.colorScheme.primary` and `MaterialTheme.typography.titleMedium`.
- The XML theme in `res/values/themes.xml` only styles the window before Compose draws.

---

### 2. Dynamic UI engine — `core/ui/dynamic/`

You describe a screen **as data** in Kotlin, and the engine renders it at runtime. There is no
network or JSON involved; the schema is plain Kotlin, so the compiler checks it.

| File | What it contains |
|---|---|
| `UiSchema.kt` | `UiNode` sealed types, `Validator`s, the `uiSchema { }` builder, `flatten()` / `validate()` helpers |
| `DynamicRenderer.kt` | `DynamicScreen` composable, `DynamicFormState`, `rememberDynamicFormState()` |

**Node types**

| Node | Renders as | Notes |
|---|---|---|
| `VerticalList` | `LazyColumn` at the root, `Column` when nested | avoids the nested-lazy-list crash |
| `HorizontalList` | `LazyRow` | `itemWidthDp` gives every item the same width |
| `CardNode` | `Card` / clickable `ElevatedCard` | `title`, `subtitle`, children, optional `actionId` |
| `TextNode` | `Text` | `TextStyleToken.HEADLINE / TITLE / BODY / CAPTION` |
| `ButtonNode` | `Button` / `OutlinedButton` / `TextButton` | `submitsForm = true` validates the form first |
| `ToggleNode` | label + `Switch` | value stored under `key` |
| `TextInputNode` | `OutlinedTextField` | `kind` (TEXT/NUMBER/EMAIL/PASSWORD/URI), `validators`, `default` |
| `SpacerNode`, `DividerNode` | spacing / divider | |

**Validators:** `Required`, `MinLength(n)`, `MaxLength(n)`, `Pattern(regex, msg)`,
`NumberRange(min, max)`, plus the presets `Validator.Email`, `Validator.Ipv4` and
`Validator.MacAddress`. Optional validators accept empty strings; combine them with `Required()`
to make a field mandatory.

**Example**

```kotlin
val schema = uiSchema {
    text("Add device", TextStyleToken.HEADLINE)
    row(itemWidthDp = 160) {                       // horizontal carousel
        card(title = "Router", actionId = "open_router")
        card(title = "Logs", actionId = "open_logs")
    }
    card(title = "Rule") {
        input("name", "Device name", validators = listOf(Validator.Required()))
        input("mac", "MAC", validators = listOf(Validator.Required(), Validator.MacAddress))
        input("minutes", "Minutes", kind = InputKind.NUMBER, default = "30",
              validators = listOf(Validator.NumberRange(0, 1440)))
        toggle("notify", "Notify me", default = true)
        button("Save", actionId = "save", submitsForm = true)
    }
}

@Composable
fun RuleScreen(vm: RuleViewModel) {
    DynamicScreen(schema) { actionId, values ->
        // values: Map<String, Any> — text inputs are String, toggles are Boolean
        if (actionId == "save") vm.save(values["name"] as String, values["mac"] as String)
    }
}
```

- The schema only says **what** was tapped (`actionId`). Your callback decides **what happens**.
- To pre-fill or read values from outside the screen, create the state yourself:
  `val state = rememberDynamicFormState(schema)`, then call `DynamicScreen(schema, state = state)`.
  Read `state.text["name"]` and `state.toggles["notify"]`.
- Validation is a pure function (`schema.validate(map)`), so you can unit-test it without Compose.
- For server-driven UI later, add `@Serializable` to the node classes and decode JSON into them.

---

### 3. UiStateView & SectionHeader — `core/ui/components/UiStateView.kt`

`UiStateView` shows a spinner while loading, an error message with a Retry button on failure, and
your content on success.

```kotlin
val state by vm.todo.collectAsStateWithLifecycle()
UiStateView(state, onRetry = vm::load) { todo -> Text(todo.title) }

SectionHeader("Settings")   // small primary-coloured section title
```

It depends on `core/network/UiState.kt`.

---

### 4. Component showcase — `core/ui/showcase/ComponentShowcase.kt`

A gallery of common Compose patterns. Each pattern is its own composable, so you can copy just the
one you need:

| Composable | Pattern |
|---|---|
| `Counter` / `StatefulCounter` | **State hoisting**: a stateless component plus a stateful wrapper using `rememberSaveable` |
| `DialogDemo` | `AlertDialog` driven by a boolean state |
| `BottomSheetDemo` | `ModalBottomSheet` that animates closed before it's removed |
| `SnackbarDemo` | `showSnackbar` with an **Undo** action and its result |
| `SelectionDemo` | `Checkbox`, `Slider`, `LinearProgressIndicator` |
| `MenuAndChipsDemo` | `DropdownMenu`, `AssistChip`, `FilterChip` |
| `ShowcaseSection` | titled card wrapper |

```kotlin
val snackbar = remember { SnackbarHostState() }
Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
    ComponentShowcase(snackbar, Modifier.padding(padding))
}
```

---

### 5. UiState & Result helpers — `core/network/UiState.kt`

```kotlin
sealed interface UiState<out T> { Idle; Loading; Success(data); Error(message, cause) }
```

| Helper | Use |
|---|---|
| `Result<T>.toUiState()` | convert an `ApiClient` result into UI state |
| `UiState<T>.map { }` | transform the success value |
| `resultOf { }` | like `runCatching`, but **re-throws `CancellationException`** (use it around suspend calls) |

```kotlin
_state.value = UiState.Loading
_state.value = api.get<Todo>("todos/1").toUiState()
```

---

### 6. ApiClient — `core/network/ApiClient.kt`

A thin wrapper around a Ktor `HttpClient`. It replaces Retrofit + OkHttp + Gson. **No call
throws**: every request returns `Result<T>`.

```kotlin
@Serializable data class Todo(val id: Int, val title: String, val completed: Boolean)
@Serializable data class NewTodo(val title: String)

val api = ApiClient(
    baseUrl = "https://jsonplaceholder.typicode.com",
    defaultHeaders = mapOf("X-Api-Key" to "…"),   // sent on every request
    enableLogging = true,                          // Logcat tag "ApiClient"
    timeoutMillis = 15_000,
)

val one: Result<Todo>  = api.get("todos/1", query = mapOf("expand" to "user"))
val made: Result<Todo> = api.post<Todo, NewTodo>("todos", NewTodo("Write docs"),
                                                 headers = mapOf("Authorization" to "Bearer $t"))
val abs: Result<Todo>  = api.get("https://other.host/todo/9")   // absolute URLs skip baseUrl

one.onSuccess { … }.onFailure { e -> … }
```

- DTOs must be annotated `@Serializable`. Unknown JSON fields are ignored.
- Non-2xx responses become a failed `Result`.
- `api.http` gives you the raw Ktor client for streaming and other advanced use.
- Tests: pass `engine = MockEngine { … }` (see `JsonRpcClientTest.kt`).
- Create one instance and share it (the demo keeps it in `TemplateApp`). Call `close()` when you're done with it.
- Don't use it for SSE or WebSockets: its request timeout would cut long-lived streams. Use `RemoteEventListener` instead.

---

### 7. JSON-RPC 2.0 client — `core/network/JsonRpcClient.kt`

```kotlin
val rpc = JsonRpcClient(api, endpoint = "https://host/rpc") {
    mapOf("Authorization" to "Bearer $token")     // re-evaluated on every call
}
val raw: Result<JsonElement> = rpc.call("add", buildJsonArray { add(1); add(2) })
val sum: Result<Int>         = rpc.callTyped("add", buildJsonArray { add(1); add(2) })
```

- Request IDs auto-increment.
- A JSON-RPC `error` object becomes a failed `Result` holding `JsonRpcException` (with `.error.code` and `.error.message`).
- Wire models: `JsonRpcRequest`, `JsonRpcResponse`, `JsonRpcError`.

---

### 8. OpenWrt ubus client — `core/network/OpenWrtUbusClient.kt`

Talks to OpenWrt's `rpcd` through `http://<router>/ubus`.

```kotlin
val ubus = OpenWrtUbusClient(api, routerBaseUrl = "http://192.168.1.1")
ubus.login("root", "password").getOrThrow()           // stores ubus_rpc_session
val board = ubus.call("system", "board").getOrThrow()  // JsonObject
val hosts = ubus.call("luci-rpc", "getHostHints")
val fw    = ubus.call("uci", "get", buildJsonObject { put("config", "firewall") })
val objs  = ubus.list("*")
ubus.logout()
```

- A non-zero ubus status becomes `UbusException(code)`, with a readable reason (6 = permission denied, 4 = not found, …).
- **Router setup:** `opkg install uhttpd-mod-ubus rpcd`. The user also needs an ACL in `/usr/share/rpcd/acl.d/` for the objects you call.
- The router IP must be allowed for cleartext HTTP (see the next section). `192.168.1.1` already is.

---

### 9. Cleartext LAN policy — `res/xml/network_security_config.xml`

HTTPS is required everywhere except for a list of local hosts:
- loopback: `localhost`, `127.0.0.1`, and `10.0.2.2` (the emulator's address for your computer)
- common router IPs: `192.168.1.1`, `192.168.0.1`, `192.168.8.1`, `192.168.100.1`, `10.0.0.1`, `10.0.0.138`, `10.1.1.1`
- any hostname under `.lan`, `.local` or `.home.arpa` (for example `http://openwrt.lan`)

> **Android does not support IP ranges here.** You can't write `192.168.*`. Add each device IP as
> its own `<domain includeSubdomains="false">192.168.50.10</domain>` line. If you really need
> every private IP, set `cleartextTrafficPermitted="true"` on `base-config`. That's less secure:
> it also allows plain HTTP to public sites.

This file only affects **outgoing** requests. It doesn't limit the embedded webhook server.

---

### 10. NetworkUtils — `core/network/NetworkUtils.kt`

```kotlin
NetworkUtils.localIpv4Addresses(context)   // ["192.168.1.42"] — show "POST to http://ip:8080/webhook"
NetworkUtils.isOnline(context)             // active network reports internet access
```

Requires the `ACCESS_NETWORK_STATE` permission.

---

### 11. LocalWebhookServer — `core/webhook/LocalWebhookServer.kt`

An embedded HTTP server (Ktor + CIO) that listens on `0.0.0.0:<port>`.

| Endpoint | Behaviour |
|---|---|
| `GET /` | `OK` (health check) |
| `POST /webhook` | JSON `{"title": "...", "message": "...", "source": "..."}` (`title` and `source` optional) → `202 {"ok":true,"detail":"Delivered"}` |

Error responses: `401` when the shared secret is wrong, `400` for invalid JSON. CORS is enabled
so browser `fetch()` calls can reach the server.

```kotlin
val server = LocalWebhookServer(port = 8080, sharedSecret = "changeme") { payload, rawJson ->
    notifications.showAlert(payload.title, payload.message)
}
withContext(Dispatchers.IO) { server.start() }   // binding a socket is I/O; keep it off the main thread
server.stop()
```

To keep it alive in the background, run it inside `WebhookService` (next sections). On its own it
has no lifecycle.

**Sending to it**

```bash
curl -X POST -H "Content-Type: application/json" -H "X-Webhook-Secret: changeme" \
     -d '{"title":"Build","message":"main is green"}' http://192.168.1.42:8080/webhook
```

```js
// Tampermonkey — GM_xmlhttpRequest bypasses CORS; add "@grant GM_xmlhttpRequest" and "@connect *"
GM_xmlhttpRequest({
  method: "POST", url: "http://192.168.1.42:8080/webhook",
  headers: { "Content-Type": "application/json", "X-Webhook-Secret": "changeme" },
  data: JSON.stringify({ title: "Page alert", message: document.title })
});
```

---

### 12. RemoteEventListener — `core/webhook/RemoteEventListener.kt`

Receives events **over the internet**, so they arrive even when the phone isn't on the sender's LAN.
Each method returns a cold `Flow<WebhookEvent>` that **reconnects automatically**, waiting 1 s,
2 s, 4 s … up to 60 s between attempts.

```kotlin
val listener = RemoteEventListener()
scope.launch {
    listener.ntfyEvents("https://ntfy.sh/my-secret-topic", authToken = null)
        .collect { event -> notify(event.payload) }
}
scope.launch {
    listener.webSocketMessages("wss://example.com/events", headers = mapOf("Authorization" to "Bearer …"))
        .collect { event -> notify(event.payload) }
}
listener.close()
```

- Collecting the flow opens the connection; cancelling the coroutine closes it.
- **ntfy:** subscribes to `<topicUrl>/sse`. Only `message` events are passed on (`open` and `keepalive` are ignored). Send with `curl -H "Title: Door" -d "Opened" ntfy.sh/my-secret-topic`.
- **WebSocket:** a text frame that's valid `WebhookPayload` JSON is decoded; any other text becomes `WebhookPayload(title = "WebSocket", message = text)`.
- It uses its own Ktor client with no request timeout, which long-lived streams need.

---

### 13. WebhookService — `core/webhook/WebhookService.kt`

A **foreground service** that hosts the LAN server and, optionally, one remote listener. It meets
Android 14's foreground-service rules. For every event it:

1. shows a high-priority notification, and
2. emits a `WebhookEvent` on `WebhookService.events`.

```kotlin
WebhookService.start(
    context,
    port = 8080,
    sharedSecret = "changeme",                         // optional
    ntfyTopicUrl = "https://ntfy.sh/my-secret-topic",  // optional (takes precedence over webSocketUrl)
    webSocketUrl = null,                               // optional
)
WebhookService.stop(context)

val status by WebhookService.status.collectAsStateWithLifecycle()   // isRunning, port, remoteUrl, receivedCount, error
WebhookService.events.collect { event -> repo.log(event.payload.title, event.payload.message, event.channel.tag) }
WebhookService.notificationIcon = R.drawable.ic_notification         // set once in Application.onCreate
```

- Call `start()` while the app is **in the foreground**; Android restricts starting foreground services from the background. Calling it again with new settings reconfigures the running service.
- The service notification has a **Stop** button.
- Manifest entries it needs (already present): the permissions `FOREGROUND_SERVICE`,
  `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS` and `INTERNET`, plus
  ```xml
  <service android:name=".core.webhook.WebhookService" android:exported="false"
           android:foregroundServiceType="specialUse">
      <property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="…" />
  </service>
  ```
- Why `specialUse`: `dataSync` is limited to 6 hours a day on Android 15, and `connectedDevice` needs extra permissions. Google Play asks you to explain `specialUse` when you publish.
- The service doesn't save anything to the database. In the demo, `TemplateApp` collects `events` and writes them to Room.

---

### 14. NotificationHelper — `core/notifications/NotificationHelper.kt`

```kotlin
val helper = NotificationHelper(context, smallIcon = R.drawable.ic_notification)
helper.createChannels()                    // once, in Application.onCreate (safe to repeat)
helper.showAlert("Title", "Long body…")    // returns the id, or null if notifications are blocked
helper.canPostNotifications()              // permission granted AND notifications enabled
val n = helper.buildServiceNotification("Running", "Listening on :8080", stopPendingIntent)
helper.update(id, n); helper.cancel(id)
```

| Channel id | Importance | Used for |
|---|---|---|
| `alerts_high_priority` | HIGH (pop-up banner + sound) | webhook alerts |
| `background_service` | LOW (silent) | foreground-service notification |

- Tapping an alert opens your app's launcher activity. No Activity class is hard-coded.
- `smallIcon` must be a white-on-transparent drawable. The default is a system icon.

---

### 15. Notification permission — `core/notifications/NotificationPermission.kt`

Since Android 13, apps must request `POST_NOTIFICATIONS` at runtime. This handles the request from Compose:

```kotlin
val permission = rememberNotificationPermissionState(onResult = { granted -> … })

when {
    permission.isGranted -> Text("Notifications on")
    permission.hasRequested && !permission.shouldShowRationale ->
        Button(onClick = permission::openAppSettings) { Text("Open settings") }  // permanently denied
    else -> Button(onClick = permission::request) { Text("Allow notifications") }
}
```

It re-checks every time the screen resumes, so coming back from system Settings updates the UI.

---

### 16. Room database — `core/database/`

| File | Purpose |
|---|---|
| `AppDatabase.kt` | `@Database(version = 1)`, singleton `AppDatabase.getInstance(context)`, file `app.db` |
| `entity/WebhookLogEntity.kt` | table `webhook_logs`: `id, title, message, source, raw_payload, received_at` |
| `entity/RouterRuleEntity.kt` | table `router_rules`: `id, device_name, mac_address (unique), block_duration_minutes, created_at, expires_at?, is_enabled` + `isExpired(now)` |
| `dao/WebhookLogDao.kt` | `observeRecent(limit)`, `observeCount()`, `insert`, `deleteOlderThan`, `deleteAll` |
| `dao/RouterRuleDao.kt` | `observeAll()`, `getById`, `getByMac`, `upsert`, `delete`, `setEnabled`, `deleteExpired` |
| `repository/WebhookLogRepository.kt` | `recentLogs` (Flow, last 200), `count`, `log(...)`, `pruneOlderThan(days)`, `clear()` |
| `repository/RouterRuleRepository.kt` | `rules` (Flow), `addOrReplace(name, mac, minutes)`, `setEnabled`, `delete`, `deleteExpired`, `normalizeMac()` |

```kotlin
val db = AppDatabase.getInstance(context)
val rules = RouterRuleRepository(db.routerRuleDao())

// In a ViewModel:
val list = rules.rules.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
viewModelScope.launch {
    rules.addOrReplace("TV", "aa-bb-cc-dd-ee-ff", blockMinutes = 60)   // MAC → "AA:BB:CC:DD:EE:FF"
        .onFailure { showError(it.message) }
}
```

- Functions that return a `Flow` update the UI automatically whenever the table changes.
- Write functions are `suspend`, and Room runs them off the main thread.
- `addOrReplace` validates its input and returns a failed `Result` for bad input. `blockMinutes = 0` means "never expires". Using the same MAC replaces the existing rule.
- **Adding a table or column:** edit the entity, bump `version`, and add a `Migration`. The build
  currently uses `fallbackToDestructiveMigration()`, which **wipes the database** on a version
  change. That's fine during development, not after release. Schema JSON is written to `app/schemas/`.

---

### 17. Demo app — `demo/`

| File | Role |
|---|---|
| `TemplateApp.kt` | `Application` and a simple manual DI container (`database`, repositories, `apiClient`, `notificationHelper`); saves `WebhookService.events` to Room |
| `MainActivity.kt` | the single activity: `enableEdgeToEdge()` + `AppTheme { AppNavHost() }` |
| `navigation/AppNavHost.kt` | type-safe routes: `HomeRoute`, `DynamicUiRoute`, `ShowcaseRoute`, `NetworkRoute`, `WebhookRoute`, `DatabaseRoute` |
| `components/DemoScaffold.kt` | top bar with back arrow + snackbar host |
| `screens/HomeScreen.kt` | list of the demos |
| `screens/DynamicUiDemoScreen.kt` | example dynamic schema (carousel, validated forms) |
| `screens/ShowcaseScreen.kt` | hosts `ComponentShowcase` |
| `screens/NetworkDemoScreen.kt` | `NetworkViewModel`: GET (jsonplaceholder), POST (httpbin), OpenWrt login + `system.board` |
| `screens/WebhookDemoScreen.kt` | `WebhookViewModel`: permission card, start/stop service, LAN URL, **Send test** (posts to the app's own server), log list |
| `screens/DatabaseDemoScreen.kt` | `DatabaseViewModel`: router-rule add/replace, enable switch, delete, delete expired |

**ViewModel pattern used everywhere:**

```kotlin
class MyViewModel(private val repo: Repo) : ViewModel() {
    private val _state = MutableStateFlow(MyUiState())
    val state: StateFlow<MyUiState> = _state.asStateFlow()
    companion object {
        val Factory = viewModelFactory {
            initializer { MyViewModel((this[APPLICATION_KEY] as TemplateApp).repo) }
        }
    }
}
@Composable fun MyScreen(vm: MyViewModel = viewModel(factory = MyViewModel.Factory)) {
    val state by vm.state.collectAsStateWithLifecycle()
}
```

**Testing the webhook end to end:** open *Webhooks & notifications*, tap **Allow**, then
**Start**, then **Send test**. A notification appears and a log row is added. Next, send a `curl`
request from your computer to the URL shown on screen. For delivery when you're off the LAN,
enter an ntfy topic URL, tap **Restart**, and run `curl -d hi ntfy.sh/<topic>`.

---

## Scripts, VS Code & CI

### `scripts/validate.sh`

| Command | Runs |
|---|---|
| `scripts/validate.sh --fast` | `compileDebugKotlin`: syntax, types, Compose compiler |
| `scripts/validate.sh` | `compileDebugKotlin`, `lintDebug`, `testDebugUnitTest` |

- Every step runs even if an earlier one fails, then a PASS/FAIL summary is printed.
- Exit codes: `0` passed, `1` a step failed, `2` environment problem (JDK < 17, SDK missing).
- Reports: `app/build/reports/lint-results-debug.html` and `app/build/reports/tests/testDebugUnitTest/index.html`.

### `scripts/build.sh`

Builds the debug and release APKs and copies them to `dist/` as
`android-template-<versionName>-<gitsha>-{debug|release|release-unsigned}.apk`.
Options: `--debug-only`, `--release-only`.

To sign the release APK, set these before running:

```bash
export KEYSTORE_PATH=/abs/path/release.jks KEYSTORE_PASSWORD=… KEY_ALIAS=release KEY_PASSWORD=…
# Create a keystore once:
keytool -genkeypair -v -keystore release.jks -alias release -keyalg RSA -keysize 4096 -validity 10000
```

Without these variables the release APK is **unsigned**.

### VS Code (`.vscode/tasks.json`)

Open the task list with `Ctrl+Shift+P` → *Tasks: Run Task*:
- **Validate (fast)**: the default test task
- **Validate (full)**
- **Build APKs**: the default build task (`Ctrl+Shift+B`)
- **Install & launch debug APK**

Kotlin compiler errors appear in the **Problems** panel. On Windows, the tasks use
`C:\Program Files\Git\bin\bash.exe`.

### GitHub Actions (`.github/workflows/android-build.yml`)

Runs on every push to `main`, or manually with **Run workflow**. It sets up JDK 17 and Gradle
caching, runs `validate.sh`, uploads the lint/test reports, decodes the keystore, runs `build.sh`,
and uploads the `app-debug` and `app-release` artifacts.

To sign release builds, add these repository secrets: `KEYSTORE_BASE64` (`base64 -w0 release.jks`),
`KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

---

## Copying a component into another project

1. Copy the files listed for the component in [`TEMPLATE_INDEX.md`](TEMPLATE_INDEX.md), including
   any files it depends on. For example, `OpenWrtUbusClient` also needs `JsonRpcClient`,
   `ApiClient` and `UiState`.
2. Change the `package` line (and imports) to match the new project.
3. Add the library versions to the new project's `gradle/libs.versions.toml`, and the
   `implementation(libs.…)` lines to its `app/build.gradle.kts`. Plugins: Room needs `ksp`;
   anything `@Serializable` needs `kotlin-serialization`.
4. Add the manifest permissions and service entries the component lists.
5. Build and check that it compiles.

Dependencies between files inside `core/`:

```
DynamicRenderer → UiSchema           UiStateView → UiState
ApiClient → UiState                  JsonRpcClient → ApiClient       OpenWrtUbusClient → JsonRpcClient
LocalWebhookServer → WebhookPayload  RemoteEventListener → WebhookPayload
WebhookService → webhook/*, NotificationHelper
repositories → DAOs → entities       (Theme, ComponentShowcase, NetworkUtils, notifications/* stand alone)
```

---

## Customising the template

| What | Where |
|---|---|
| App name | `res/values/strings.xml` → `app_name` |
| Package / application ID | `namespace` and `applicationId` in `app/build.gradle.kts`. Also move the source folders, update every `package` line, and update the `adb shell am start` task in `.vscode/tasks.json` |
| Version | `versionCode` / `versionName` in `app/build.gradle.kts` |
| Brand colours | `core/ui/theme/Theme.kt` |
| Launcher / notification icons | `res/drawable/ic_launcher_*.xml`, `res/drawable/ic_notification.xml` |
| Library versions | `gradle/libs.versions.toml` |
| Cleartext hosts | `res/xml/network_security_config.xml` |
| Shrinking (R8) | set `isMinifyEnabled = true`; rules are already in `app/proguard-rules.pro` |
| Lint rules | `lint { }` block in `app/build.gradle.kts` |
| Real DI (Hilt/Koin) | move the `by lazy` properties in `TemplateApp` into DI modules |

---

## Troubleshooting

| Symptom | Fix |
|---|---|
| `validate.sh` exits with code 2 | set `JAVA_HOME` to JDK 17–23, and `ANDROID_HOME` or `sdk.dir` in `local.properties` |
| `Unsupported class file major version` | Gradle is running on a JDK that's too new; use JDK 17–23 |
| `CLEARTEXT communication to X not permitted` | add the host to `network_security_config.xml` |
| Webhook unreachable from your computer | phone and computer must be on the same Wi-Fi; check the IP shown on screen; some networks isolate clients (guest Wi-Fi) |
| No notification appears | grant the permission (Webhooks screen card); check the app's notification settings and the "Alerts" channel |
| `ForegroundServiceStartNotAllowedException` | start the service only while the app is visible |
| ubus `permission denied (6)` | wrong password, or the router user has no rpcd ACL for that object |
| Room crash after changing an entity | bump `version` in `AppDatabase` (dev builds wipe the database) |
| `gradlew: bad interpreter` / `\r` errors | the script got CRLF line endings; `.gitattributes` forces LF, so run `git add --renormalize .` |

---

## Legacy → modern cheat sheet

| Java/XML era | This template |
|---|---|
| `RecyclerView` + Adapter + ViewHolder | `LazyColumn` / `LazyRow` + `items(list, key = { it.id })` |
| XML layouts, `findViewById`, ViewBinding | `@Composable` functions |
| `LiveData` + `observe()` | `StateFlow` + `collectAsStateWithLifecycle()` |
| `AsyncTask` / Executors / RxJava | coroutines: `viewModelScope.launch`, `suspend fun` |
| Retrofit + OkHttp + Gson | Ktor + kotlinx.serialization (`ApiClient`) |
| OkHttp `MockWebServer` | Ktor `MockEngine` |
| `SQLiteOpenHelper` + Cursor | Room `@Entity` / `@Dao` + `Flow` |
| kapt | KSP |
| `nav_graph.xml` + Safe Args | `@Serializable` routes + `composable<Route>` |
| `onRequestPermissionsResult` | `rememberLauncherForActivityResult(RequestPermission())` |
| `onSaveInstanceState` | `rememberSaveable` / ViewModel |
| `AlertDialog.Builder`, `BottomSheetDialogFragment` | `AlertDialog { }`, `ModalBottomSheet { }` |
| `Snackbar.make(view, …)` | `SnackbarHostState.showSnackbar()` in a `Scaffold` |
| `styles.xml` theme attributes | `MaterialTheme(colorScheme, typography)` |
| `CoordinatorLayout` + `Toolbar` | `Scaffold` + `TopAppBar` |
| `NanoHTTPD` | Ktor server (`LocalWebhookServer`) |
| OkHttp `WebSocketListener` + manual reconnect | `RemoteEventListener` flows |
