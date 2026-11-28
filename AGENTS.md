# AGENTS.md — Complete project summary for AI coding agents

**Read this file instead of the whole repo.** It lists every file, its public API (exact names and
signatures), how the files connect, the build setup, conventions, known pitfalls, and step-by-step
recipes. Open a source file only when you need to **edit** it or copy its full body.
Human-oriented docs: `README.md`. Feature → deps/manifest table: `TEMPLATE_INDEX.md`.

---

## 0. TL;DR

- **What:** an Android **template and snippet library**, not a product. The reusable code is in
  `core/` (UI engine, Ktor networking, webhook server + listener, notifications, Room). `demo/` is a
  small app that connects everything so the project compiles and runs.
- **Stack:** Kotlin 2.1.0, Jetpack Compose (BOM 2024.12.01, Material 3), Navigation Compose 2.8.5
  (type-safe routes), Ktor 3.0.3 client + server (CIO engine), kotlinx.serialization 1.7.3,
  Room 2.6.1 + KSP 2.1.0-1.0.29, Coroutines 1.9.0, lifecycle 2.8.7.
  AGP 8.7.3, Gradle 8.11.1 (wrapper committed), JDK 17–23. `minSdk 34`, `targetSdk 35`, `compileSdk 35`.
- **One Gradle module (`:app`).** "Modules" are **packages**. Base package / namespace /
  applicationId: `com.example.template`. Source root: `app/src/main/java/com/example/template/`.
- **Verify every change with** `scripts/validate.sh --fast` (compile only), and
  `scripts/validate.sh` (compile + lint + unit tests) before you finish. Exit codes: 0 pass, 1 fail, 2 environment problem.
- **Build status:** the code was written by hand and **has never been compiled** (no Android SDK on
  the authoring machine). The parts most likely to need fixes on the first real build: Ktor 3.0 server
  API (`embeddedServer` params, `EmbeddedServer<*, *>.stop`), the Ktor client `sse(...)` signature,
  `MockEngine`'s `OutgoingContent.toByteArray()`, and lint findings. Fix what the compiler reports;
  don't redesign.
- **Style rule (from the owner):** the owner last used Java/XML. **Every class, composable, and
  function must have concise comments**, including mappings to legacy concepts where helpful
  (e.g. "LazyColumn ~ RecyclerView"). Keep `core/` files **loosely coupled and copy-paste friendly**:
  no DI framework annotations, no `demo/` imports, no app `R` references.

---

## 1. File map (every file, one line each)

```
/
├── AGENTS.md                ← this file
├── README.md                ← human docs: per-component usage, setup, troubleshooting
├── TEMPLATE_INDEX.md        ← feature → files / libs.versions.toml keys / manifest / 1-line usage
├── PROMPT.md                ← original spec from the owner (requirements source of truth)
├── LICENSE
├── .gitattributes           ← LF for gradlew/*.sh, CRLF for *.bat, jar binary
├── .gitignore               ← build/, .gradle/, .kotlin/, dist/, local.properties, *.jks, *.keystore
├── settings.gradle.kts      ← repos (google, mavenCentral, gradlePluginPortal), FAIL_ON_PROJECT_REPOS, include(":app")
├── build.gradle.kts         ← root: 5 plugins `apply false`
├── gradle.properties        ← -Xmx4g, caching, parallel, useAndroidX, nonTransitiveRClass
├── gradle/libs.versions.toml← version catalog (see §3)
├── gradle/wrapper/          ← gradle-wrapper.jar + properties (8.11.1, sha256-pinned)
├── gradlew, gradlew.bat
├── scripts/validate.sh      ← compile/lint/test runner with summary (see §8)
├── scripts/build.sh         ← assembleDebug/Release → dist/ (see §8)
├── .vscode/tasks.json       ← tasks: validate fast/full, build, install; Git Bash on Windows; kotlinc problem matcher
├── .github/workflows/android-build.yml ← CI (see §8)
└── app/
    ├── build.gradle.kts     ← android{} config, signing from env, lint, packaging excludes, ksp schema dir (see §3)
    ├── proguard-rules.pro   ← kotlinx.serialization + Ktor keep rules (R8 currently OFF)
    └── src/
        ├── main/AndroidManifest.xml          (see §4)
        ├── main/res/xml/network_security_config.xml  (see §4)
        ├── main/res/values/strings.xml       app_name = "Android Template"
        ├── main/res/values{,-night}/themes.xml  Theme.Template → android:Theme.Material(.Light).NoActionBar
        ├── main/res/drawable/ic_notification.xml  monochrome bell (status-bar icon)
        ├── main/res/drawable/ic_launcher_{foreground,background}.xml
        ├── main/res/mipmap-anydpi/ic_launcher.xml adaptive icon (no PNGs needed at minSdk 34)
        ├── main/java/com/example/template/
        │   ├── core/ui/theme/Theme.kt
        │   ├── core/ui/dynamic/UiSchema.kt
        │   ├── core/ui/dynamic/DynamicRenderer.kt
        │   ├── core/ui/components/UiStateView.kt
        │   ├── core/ui/showcase/ComponentShowcase.kt
        │   ├── core/network/UiState.kt
        │   ├── core/network/ApiClient.kt
        │   ├── core/network/JsonRpcClient.kt
        │   ├── core/network/OpenWrtUbusClient.kt
        │   ├── core/network/NetworkUtils.kt
        │   ├── core/webhook/WebhookPayload.kt
        │   ├── core/webhook/LocalWebhookServer.kt
        │   ├── core/webhook/RemoteEventListener.kt
        │   ├── core/webhook/WebhookService.kt
        │   ├── core/notifications/NotificationHelper.kt
        │   ├── core/notifications/NotificationPermission.kt
        │   ├── core/database/AppDatabase.kt
        │   ├── core/database/entity/WebhookLogEntity.kt
        │   ├── core/database/entity/RouterRuleEntity.kt
        │   ├── core/database/dao/WebhookLogDao.kt
        │   ├── core/database/dao/RouterRuleDao.kt
        │   ├── core/database/repository/WebhookLogRepository.kt
        │   ├── core/database/repository/RouterRuleRepository.kt
        │   ├── demo/TemplateApp.kt
        │   ├── demo/MainActivity.kt
        │   ├── demo/navigation/AppNavHost.kt
        │   ├── demo/components/DemoScaffold.kt
        │   └── demo/screens/{Home,DynamicUiDemo,Showcase,NetworkDemo,WebhookDemo,DatabaseDemo}Screen.kt
        └── test/java/com/example/template/
            ├── core/ui/dynamic/UiSchemaTest.kt
            ├── core/network/JsonRpcClientTest.kt
            └── core/webhook/WebhookParsingTest.kt
```

Generated / ignored output: `app/build/`, `dist/` (APKs), `app/schemas/` (Room schema JSON;
created by KSP on the first build and **meant to be committed**), `local.properties` (`sdk.dir`).

---

## 2. Dependency graph inside `core/`

```
ui/dynamic/DynamicRenderer ─► ui/dynamic/UiSchema
ui/components/UiStateView  ─► network/UiState
network/ApiClient          ─► network/UiState (resultOf)
network/JsonRpcClient      ─► network/ApiClient
network/OpenWrtUbusClient  ─► network/JsonRpcClient
webhook/LocalWebhookServer ─► webhook/WebhookPayload
webhook/RemoteEventListener─► webhook/WebhookPayload
webhook/WebhookService     ─► webhook/{LocalWebhookServer,RemoteEventListener,WebhookPayload}, notifications/NotificationHelper
database/repository/*      ─► database/dao/* ─► database/entity/*
Standalone: ui/theme, ui/showcase, network/NetworkUtils, notifications/*
```

**Rule:** `core/webhook` must not import `core/database`. The link is made in `demo/TemplateApp`,
which collects `WebhookService.events` and calls `WebhookLogRepository.log(...)`. Keep this
decoupling when you add features: `core/` packages talk through Flows and callbacks, and `demo/`
(or the consuming app) connects them.

---

## 3. Build configuration

**`gradle/libs.versions.toml` keys** (reference them as `libs.<key with - replaced by .>`):

- versions: `agp`, `kotlin`, `ksp`, `coreKtx`, `lifecycle`, `activityCompose`, `composeBom`,
  `navigationCompose`, `ktor`, `kotlinxSerialization`, `coroutines`, `room`, `junit`
- libraries:
  - AndroidX: `androidx-core-ktx`, `androidx-lifecycle-runtime-ktx`,
    `androidx-lifecycle-runtime-compose`, `androidx-lifecycle-viewmodel-compose`, `androidx-activity-compose`
  - Compose (versions from the BOM): `androidx-compose-bom`, `androidx-compose-ui`,
    `androidx-compose-ui-graphics`, `androidx-compose-ui-tooling`, `androidx-compose-ui-tooling-preview`,
    `androidx-compose-material3`, `androidx-compose-material-icons-core`, `androidx-navigation-compose`
  - Room: `androidx-room-runtime`, `androidx-room-ktx`, `androidx-room-compiler`
  - Ktor client: `ktor-client-core`, `ktor-client-cio`, `ktor-client-content-negotiation`,
    `ktor-client-logging`, `ktor-client-mock` (tests), `ktor-serialization-kotlinx-json`
  - Ktor server: `ktor-server-core`, `ktor-server-cio`, `ktor-server-content-negotiation`, `ktor-server-cors`
  - Kotlin: `kotlinx-serialization-json`, `kotlinx-coroutines-android`
  - Tests: `junit`
- plugins: `android-application`, `kotlin-android`, `kotlin-compose`, `kotlin-serialization`, `ksp`

**`app/build.gradle.kts` essentials**
- Plugins: android-application, kotlin-android, kotlin-compose, kotlin-serialization, ksp.
- `namespace = applicationId = "com.example.template"`, `versionCode 1`, `versionName "1.0.0"`
  (`build.sh` reads `versionName` with grep, so keep the `versionName = "x"` format).
- Release signing is created **only if** env `KEYSTORE_PATH` points to an existing file. It also
  reads `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Otherwise the output is
  `app-release-unsigned.apk`.
- `isMinifyEnabled = false` (R8 off). Java/Kotlin target 17 (`kotlin { compilerOptions { jvmTarget = JVM_17 } }`).
- `buildFeatures.compose = true`. No `buildConfig`.
- `packaging.resources.excludes`: `/META-INF/{AL2.0,LGPL2.1}`, `/META-INF/INDEX.LIST`,
  `/META-INF/DEPENDENCIES`, `/META-INF/io.netty.versions.properties`. These are needed for the Ktor jars.
- `lint`: `abortOnError = true`, `warningsAsErrors = false`, `checkReleaseBuilds = false`. Disabled:
  `GradleDependency`, `NewerVersionAvailable`, `AndroidGradlePluginVersion`, `OldTargetApi`, `InvalidPackage`.
- `testOptions.unitTests.isReturnDefaultValues = true`, so `android.util.Log` is safe in JVM tests.
- `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`.
- No `androidTest` source set and no instrumented tests.

---

## 4. Manifest & network security

`AndroidManifest.xml`
- Permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`,
  `FOREGROUND_SERVICE_SPECIAL_USE`.
- `<application android:name=".demo.TemplateApp" android:allowBackup="false" android:networkSecurityConfig="@xml/network_security_config" android:theme="@style/Theme.Template">`
- `<activity .demo.MainActivity exported=true windowSoftInputMode=adjustResize>` with the MAIN/LAUNCHER filter.
- `<service .core.webhook.WebhookService exported=false foregroundServiceType="specialUse">` with
  `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="Local HTTP webhook receiver…"/>`.

`res/xml/network_security_config.xml`
- `base-config cleartextTrafficPermitted="false"`: HTTPS everywhere by default.
- `domain-config cleartextTrafficPermitted="true"` for: `localhost`, `127.0.0.1`, `10.0.2.2`,
  `192.168.1.1`, `192.168.0.1`, `192.168.8.1`, `192.168.100.1`, `10.0.0.1`, `10.0.0.138`, `10.1.1.1`,
  plus `includeSubdomains="true"` for `lan`, `local`, `home.arpa`.
- **Android does not support CIDR or wildcard IPs here.** New LAN hosts must be added as exact
  entries. This only affects outgoing traffic; the embedded server is unaffected.

---

## 5. Public API reference (`core/`)

Paths are relative to `app/src/main/java/com/example/template/`. Signatures are exact unless marked `…`.

### 5.1 `core/ui/theme/Theme.kt`
```kotlin
@Composable fun AppTheme(darkTheme: Boolean = isSystemInDarkTheme(), dynamicColor: Boolean = true, content: @Composable () -> Unit)
private val LightColors / DarkColors   // fallback brand schemes (primary 0xFF3F51B5 …)
```

### 5.2 `core/ui/dynamic/UiSchema.kt` (pure Kotlin, no Compose imports)
```kotlin
sealed interface UiNode { val id: String }
data class VerticalList(id, children: List<UiNode>, spacingDp: Int = 12)
data class HorizontalList(id, children: List<UiNode>, spacingDp: Int = 12, itemWidthDp: Int = 200)
data class CardNode(id, title: String? = null, subtitle: String? = null, children: List<UiNode> = emptyList(), actionId: String? = null)
enum class TextStyleToken { HEADLINE, TITLE, BODY, CAPTION }
data class TextNode(id, text: String, style: TextStyleToken = BODY)
enum class ButtonStyle { FILLED, OUTLINED, TEXT }
data class ButtonNode(id, label: String, actionId: String, style: ButtonStyle = FILLED, submitsForm: Boolean = false)
data class ToggleNode(id, key: String, label: String, description: String? = null, default: Boolean = false)
enum class InputKind { TEXT, NUMBER, EMAIL, PASSWORD, URI }
data class TextInputNode(id, key: String, label: String, placeholder: String = "", kind: InputKind = TEXT, validators: List<Validator> = emptyList(), default: String = "")
data class SpacerNode(id, heightDp: Int = 8)
data class DividerNode(id)

sealed interface Validator { fun validate(value: String): String? }   // null = valid
  Validator.Required(message = "Required")
  Validator.MinLength(min, message)      // empty passes
  Validator.MaxLength(max, message)
  Validator.Pattern(pattern: String, message: String)   // full match; empty passes
  Validator.NumberRange(min: Int, max: Int, message)    // empty passes
  Validator.Email, Validator.Ipv4, Validator.MacAddress // companion presets (Pattern instances)

fun UiNode.flatten(): List<UiNode>                                  // depth-first, root included
fun UiNode.validate(values: Map<String, String>): Map<String, String> // key -> first error, failures only

class UiSchemaBuilder(prefix: String) {
  text(text, style = BODY); button(label, actionId, style = FILLED, submitsForm = false)
  toggle(key, label, description = null, default = false)
  input(key, label, placeholder = "", kind = TEXT, validators = emptyList(), default = "")
  spacer(heightDp = 8); divider()
  card(title = null, subtitle = null, actionId = null, block = {}); row(itemWidthDp = 200, block); column(block)
  build(): List<UiNode>
}
fun uiSchema(id: String = "root", block: UiSchemaBuilder.() -> Unit): VerticalList
```
Auto IDs look like `"<prefix>/<kind><n>"`, e.g. `root/card1/input0`. They're unique per tree.

### 5.3 `core/ui/dynamic/DynamicRenderer.kt`
```kotlin
@Stable class DynamicFormState(schema: UiNode) {
  val text: SnapshotStateMap<String, String>      // seeded from TextInputNode.default
  val toggles: SnapshotStateMap<String, Boolean>  // seeded from ToggleNode.default
  val errors: SnapshotStateMap<String, String>
  fun validate(schema: UiNode): Boolean            // refreshes errors
  fun values(): Map<String, Any>                   // text + toggles merged
}
@Composable fun rememberDynamicFormState(schema: UiNode): DynamicFormState
@Composable fun DynamicScreen(schema: UiNode, modifier: Modifier = Modifier, state: DynamicFormState = rememberDynamicFormState(schema),
                              contentPadding: PaddingValues = PaddingValues(16.dp), onAction: (actionId: String, values: Map<String, Any>) -> Unit)
```
Behaviour:
- A root `VerticalList` renders as a `LazyColumn` keyed by `id`. A nested `VerticalList` renders as a
  `Column`; this avoids the nested-lazy crash.
- `HorizontalList` renders as a `LazyRow` with fixed-width items.
- When `submitsForm` is true, a button runs `state.validate` and only calls `onAction` if the form is valid.
- Clickable cards always call `onAction(actionId, values)`.
- Typing in a field clears that field's error.
- Adding a node type: add a `data class … : UiNode` in `UiSchema.kt`, handle it in `flatten()` if it
  has children, add a builder method, and add a `when` branch in `RenderNode`. The compiler enforces
  the branch because the interface is sealed.

### 5.4 `core/ui/components/UiStateView.kt`
```kotlin
@Composable fun <T> UiStateView(state: UiState<T>, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null,
                                idle: @Composable () -> Unit = {}, content: @Composable (T) -> Unit)
@Composable fun SectionHeader(text: String, modifier: Modifier = Modifier)
```

### 5.5 `core/ui/showcase/ComponentShowcase.kt`
```kotlin
@Composable fun ComponentShowcase(snackbarHostState: SnackbarHostState, modifier: Modifier = Modifier)  // scrollable Column of sections
@Composable fun ShowcaseSection(title: String, content: @Composable () -> Unit)
@Composable fun Counter(count: Int, onIncrement: () -> Unit, onReset: () -> Unit, modifier: Modifier = Modifier) // stateless
@Composable fun StatefulCounter()            // rememberSaveable owner
@Composable fun DialogDemo()                 // AlertDialog
@Composable fun BottomSheetDemo()            // ModalBottomSheet (@OptIn ExperimentalMaterial3Api)
@Composable fun SnackbarDemo(snackbarHostState: SnackbarHostState)   // Undo action
@Composable fun SelectionDemo()              // Checkbox, Slider, LinearProgressIndicator
@Composable fun MenuAndChipsDemo()           // DropdownMenu, AssistChip, FilterChip
```
Icons come only from `material-icons-core` (`Icons.Default.*` / `Icons.AutoMirrored.Filled.*`).
**Don't use icons that are only in material-icons-extended**; that dependency isn't included.

### 5.6 `core/network/UiState.kt`
```kotlin
sealed interface UiState<out T> { data object Idle; data object Loading; data class Success<T>(val data: T); data class Error(val message: String, val cause: Throwable? = null) }
fun <T> Result<T>.toUiState(): UiState<T>
inline fun <T, R> UiState<T>.map(transform: (T) -> R): UiState<R>
inline fun <T> resultOf(block: () -> T): Result<T>   // runCatching that rethrows CancellationException
```

### 5.7 `core/network/ApiClient.kt`
```kotlin
class ApiClient(val baseUrl: String = "", engine: HttpClientEngine = CIO.create(), private val defaultHeaders: Map<String, String> = emptyMap(),
                enableLogging: Boolean = true, timeoutMillis: Long = 15_000) : Closeable {
  val json: Json            // ignoreUnknownKeys, isLenient, explicitNulls=false, encodeDefaults=true
  val http: HttpClient      // expectSuccess=true, ContentNegotiation(json), HttpTimeout(request=timeoutMillis, connect=10s), Logging(INFO → Log.d "ApiClient")
  suspend inline fun <reified T> get(path: String, query: Map<String, Any?> = emptyMap(), headers: Map<String, String> = emptyMap()): Result<T>
  suspend inline fun <reified T, reified B> post(path: String, body: B, headers: Map<String, String> = emptyMap()): Result<T>   // JSON body
  fun resolve(path: String): String       // absolute http(s) URL or blank baseUrl → as-is, else baseUrl/path
  fun HttpRequestBuilder.applyHeaders(extra: Map<String, String>)   // defaults + extra (extra wins)
  override fun close()
}
```
- To add PUT/DELETE, copy `post` and change `http.post` to `http.put` / `http.delete`. Keep the
  `resultOf { }` wrapper and the `reified` type parameters.
- Members used by the inline functions must be public or `@PublishedApi internal`.

### 5.8 `core/network/JsonRpcClient.kt`
```kotlin
@Serializable data class JsonRpcRequest(val jsonrpc: String = "2.0", val id: Int, val method: String, val params: JsonElement? = null)
@Serializable data class JsonRpcError(val code: Int, val message: String, val data: JsonElement? = null)
@Serializable data class JsonRpcResponse(val jsonrpc: String = "2.0", val id: JsonElement? = null, val result: JsonElement? = null, val error: JsonRpcError? = null)
class JsonRpcException(val error: JsonRpcError) : Exception
class JsonRpcClient(api: ApiClient, endpoint: String, headersProvider: () -> Map<String, String> = { emptyMap() }) {
  suspend fun call(method: String, params: JsonElement? = null): Result<JsonElement>   // error → JsonRpcException; neither result nor error → IllegalStateException
  suspend inline fun <reified T> callTyped(method: String, params: JsonElement? = null): Result<T>
}
```
IDs come from an `AtomicInteger` that starts at 1.

### 5.9 `core/network/OpenWrtUbusClient.kt`
```kotlin
class UbusException(val code: Int) : Exception     // companion describe(code): 1 invalid command … 6 permission denied … 10 connection failed
class OpenWrtUbusClient(api: ApiClient, routerBaseUrl: String = "http://192.168.1.1", extraHeaders: () -> Map<String, String> = { emptyMap() }) {
  @Volatile var sessionToken: String (private set)   // starts as ANONYMOUS_SESSION
  suspend fun login(username: String, password: String): Result<String>          // session.login, stores ubus_rpc_session
  suspend fun call(obj: String, method: String, args: JsonObject = JsonObject(emptyMap())): Result<JsonObject>
  suspend fun list(pattern: String = "*"): Result<JsonObject>
  fun logout()                                        // resets the token locally
  companion object { const val ANONYMOUS_SESSION = "000…0" (32 zeros); internal fun parseUbusResult(result: JsonArray): JsonObject }
}
```
Wire format: `POST <router>/ubus` with
`{"jsonrpc":"2.0","id":n,"method":"call","params":[session, obj, method, args]}`. The response is
`result: [status, data?]`. A status other than 0 throws `UbusException`.

### 5.10 `core/network/NetworkUtils.kt`
```kotlin
object NetworkUtils { fun localIpv4Addresses(context: Context): List<String>; fun isOnline(context: Context): Boolean }   // needs ACCESS_NETWORK_STATE
```

### 5.11 `core/webhook/WebhookPayload.kt`
```kotlin
@Serializable data class WebhookPayload(val title: String = "Webhook", val message: String, val source: String? = null)
@Serializable data class WebhookResponse(val ok: Boolean, val detail: String)
enum class WebhookChannel(val tag: String) { LAN("lan"), SSE("sse"), WEBSOCKET("websocket") }
data class WebhookEvent(val payload: WebhookPayload, val channel: WebhookChannel, val rawJson: String? = null, val receivedAt: Long = System.currentTimeMillis())
```

### 5.12 `core/webhook/LocalWebhookServer.kt`
```kotlin
class LocalWebhookServer(val port: Int = DEFAULT_PORT, sharedSecret: String? = null, onPayload: suspend (payload: WebhookPayload, rawJson: String) -> Unit) {
  val isRunning: Boolean
  @Synchronized fun start()   // embeddedServer(CIO, port, host="0.0.0.0", watchPaths=emptyList()).start(wait=false) — call OFF the main thread
  @Synchronized fun stop()    // stop(gracePeriodMillis=1000, timeoutMillis=2000)
  companion object { const val DEFAULT_PORT = 8080; const val SECRET_HEADER = "X-Webhook-Secret" }
}
```
Routes:

| Route | Response |
|---|---|
| `GET /` | `"OK"` |
| `POST /webhook` | `202 WebhookResponse(true, "Delivered")` |
| `POST /webhook`, wrong or missing secret | `401` |
| `POST /webhook`, bad JSON | `400` |

- The body is read as raw text and then decoded, so `rawJson` is available.
- Plugins: ContentNegotiation(json), and CORS (`anyHost`, POST, `Content-Type` and `X-Webhook-Secret` headers).
- Add routes inside `routing { }` in the private `Application.webhookModule()`.

### 5.13 `core/webhook/RemoteEventListener.kt`
```kotlin
class RemoteEventListener(client: HttpClient = defaultStreamingClient()) : Closeable {
  fun ntfyEvents(topicUrl: String, authToken: String? = null): Flow<WebhookEvent>          // SSE on "$topicUrl/sse", bearer auth optional
  fun webSocketMessages(url: String, headers: Map<String, String> = emptyMap()): Flow<WebhookEvent>  // Frame.Text only
  override fun close()
  companion object {
    fun defaultStreamingClient(): HttpClient   // CIO, engine.requestTimeout = 0 (infinite), install(SSE), install(WebSockets)
    internal fun backoffMillis(attempt: Int): Long   // 1000 shl attempt.coerceIn(0,6), capped 60_000
    fun parseNtfyMessage(data: String): WebhookPayload?   // only event=="message"; title = title ?: topic ?: "ntfy"; source="ntfy"
    fun parsePayloadOrText(text: String): WebhookPayload  // JSON payload, else WebhookPayload("WebSocket", text)
  }
}
```
- Both flows are built with `channelFlow` inside a private `reconnecting(label, block)` loop: retry
  on error or when the server closes the connection, with backoff. Cancellation stops the loop.
- **Pitfall:** inside `client.webSocket { }`, a bare `send(...)` sends to the server. To emit into
  the flow you must write `this@reconnecting.send(...)`.

### 5.14 `core/webhook/WebhookService.kt`
```kotlin
class WebhookService : Service() {
  data class Status(val isRunning: Boolean = false, val port: Int? = null, val remoteUrl: String? = null, val receivedCount: Int = 0, val error: String? = null)
  companion object {
    var notificationIcon: Int = android.R.drawable.stat_notify_chat   // set from Application
    val status: StateFlow<Status>
    val events: SharedFlow<WebhookEvent>          // extraBufferCapacity = 64; events are dropped when there are no collectors
    fun start(context: Context, port: Int = 8080, sharedSecret: String? = null, ntfyTopicUrl: String? = null, webSocketUrl: String? = null)  // startForegroundService
    fun stop(context: Context)
  }
}
```
Lifecycle:
- **`onCreate`:** creates the `NotificationHelper` and its channels.
- **`onStartCommand`:**
  1. If the action is STOP, stop the service.
  2. Otherwise, call `startForeground(SERVICE_NOTIFICATION_ID, notification with a Stop action, FOREGROUND_SERVICE_TYPE_SPECIAL_USE)` right away.
  3. On `Dispatchers.IO`, (re)create the server if `(port, secret)` changed.
  4. Cancel any existing remote job and start a new one (ntfy takes priority over WebSocket).
  5. Return `START_NOT_STICKY`. This is deliberate: a system restart would count as a background
     foreground-service start, which Android may reject.
- **Every event** goes to `handleEvent`, which runs `showAlert` and `events.tryEmit`, and increments `receivedCount`.
- **`onDestroy`:** stops everything and resets `status`.

Intent extras: `port`, `secret`, `ntfy_url`, `websocket_url`. Action `com.example.template.webhook.STOP`.

### 5.15 `core/notifications/NotificationHelper.kt`
```kotlin
class NotificationHelper(context: Context, @DrawableRes smallIcon: Int = android.R.drawable.ic_dialog_info) {
  fun createChannels()                         // idempotent
  fun canPostNotifications(): Boolean          // permission granted && areNotificationsEnabled()
  fun showAlert(title: String, message: String, id: Int = nextId.getAndIncrement()): Int?   // null if blocked; BigTextStyle; opens launcher activity
  fun buildServiceNotification(title: String, text: String, stopIntent: PendingIntent? = null): Notification   // ongoing, FOREGROUND_SERVICE_IMMEDIATE
  fun update(id: Int, notification: Notification); fun cancel(id: Int)
  companion object { const val CHANNEL_ALERTS = "alerts_high_priority"; const val CHANNEL_SERVICE = "background_service"; const val SERVICE_NOTIFICATION_ID = 1001 }  // alert ids start at 2000
}
```
- Uses the platform `NotificationManager`.
- `notify` calls are wrapped in `try/catch (SecurityException)`. This handles a revoked permission
  and also satisfies lint's MissingPermission check, so keep the wrapper.

### 5.16 `core/notifications/NotificationPermission.kt`
```kotlin
@Stable class NotificationPermissionState {   // internal constructor
  var isGranted: Boolean; var shouldShowRationale: Boolean; var hasRequested: Boolean   // Compose state, internal set
  fun request(); fun openAppSettings()          // ACTION_APP_NOTIFICATION_SETTINGS
}
@Composable fun rememberNotificationPermissionState(onResult: (granted: Boolean) -> Unit = {}): NotificationPermissionState
internal fun Context.findActivity(): Activity?
```
- Uses `rememberLauncherForActivityResult(RequestPermission())`.
- `LifecycleResumeEffect` re-checks on every resume.
- Permanently denied = `hasRequested && !shouldShowRationale && !isGranted`.

### 5.17 `core/database/`

**`AppDatabase`**
```kotlin
@Database(entities = [WebhookLogEntity::class, RouterRuleEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
  abstract fun webhookLogDao(): WebhookLogDao
  abstract fun routerRuleDao(): RouterRuleDao
  companion object { fun getInstance(context: Context): AppDatabase }
  // singleton; file "app.db"; .fallbackToDestructiveMigration() (dev only)
}
```

**Entities**
```kotlin
@Entity("webhook_logs", index received_at)
data class WebhookLogEntity(
  @PrimaryKey(autoGenerate) id: Long = 0, title: String, message: String, source: String,
  @ColumnInfo("raw_payload") rawPayload: String? = null,
  @ColumnInfo("received_at") receivedAt: Long = now)

@Entity("router_rules", unique index mac_address)
data class RouterRuleEntity(
  id: Long = 0, @ColumnInfo("device_name") deviceName, @ColumnInfo("mac_address") macAddress,
  @ColumnInfo("block_duration_minutes") blockDurationMinutes: Int, @ColumnInfo("created_at") createdAt: Long = now,
  @ColumnInfo("expires_at") expiresAt: Long? = null, @ColumnInfo("is_enabled") isEnabled: Boolean = true
) { fun isExpired(now: Long = System.currentTimeMillis()): Boolean }
```

**DAOs**
```kotlin
interface WebhookLogDao {
  fun observeRecent(limit: Int): Flow<List<WebhookLogEntity>>   // ORDER BY received_at DESC
  fun observeCount(): Flow<Int>
  @Insert suspend fun insert(log): Long
  suspend fun deleteOlderThan(cutoff: Long): Int
  suspend fun deleteAll()
}
interface RouterRuleDao {
  fun observeAll(): Flow<List<RouterRuleEntity>>                // created_at DESC
  suspend fun getById(id): RouterRuleEntity?
  suspend fun getByMac(mac): RouterRuleEntity?
  @Upsert suspend fun upsert(rule): Long
  @Delete suspend fun delete(rule)
  suspend fun setEnabled(id, enabled)
  suspend fun deleteExpired(now): Int
}
```

**Repositories**
```kotlin
class WebhookLogRepository(dao) {
  val recentLogs: Flow<List<WebhookLogEntity>>   // limit 200
  val count: Flow<Int>
  suspend fun log(title, message, source, rawPayload = null): Long
  suspend fun pruneOlderThan(days: Int): Int
  suspend fun clear()
}
class RouterRuleRepository(dao) {
  val rules: Flow<List<RouterRuleEntity>>
  suspend fun addOrReplace(deviceName: String, macAddress: String, blockMinutes: Int): Result<Long>
    // validates; reuses id by MAC; 0 = no expiry
  suspend fun setEnabled(rule, enabled)
  suspend fun delete(rule)
  suspend fun deleteExpired(): Int
  companion object { fun normalizeMac(input: String): String? }   // "aa-bb-…" → "AA:BB:…", null if invalid
}
```
- DAO query methods have **no default arguments**. That's deliberate, for compatibility with the Java code Room generates.

---

## 6. `demo/` (the app that connects everything)

- **`TemplateApp : Application`** is the manual DI container.
  - Properties: `appScope` (SupervisorJob + Default), and `by lazy` `database`,
    `webhookLogRepository`, `routerRuleRepository`, `apiClient = ApiClient()`,
    `notificationHelper(R.drawable.ic_notification)`.
  - `onCreate`: creates the channels, sets `WebhookService.notificationIcon`, and collects
    `WebhookService.events` into `webhookLogRepository.log(title, message, channel.tag, rawJson)`.
- **`MainActivity : ComponentActivity`** calls `enableEdgeToEdge()`, then
  `setContent { AppTheme { AppNavHost() } }`.
- **`navigation/AppNavHost.kt`:**
  - Routes are `@Serializable object`s: `HomeRoute`, `DynamicUiRoute`, `ShowcaseRoute`,
    `NetworkRoute`, `WebhookRoute`, `DatabaseRoute`.
  - Signature: `AppNavHost(navController = rememberNavController())`. Uses `composable<Route> { … }`.
  - Home navigates with `navController.navigate(route: Any)`. Other screens get `onBack = popBackStack`.
- **`components/DemoScaffold.kt`:**
  `DemoScaffold(title, onBack: (() -> Unit)? = null, snackbarHostState = remember { … }, content: @Composable (Modifier) -> Unit)`.
  It's a Scaffold + TopAppBar (`@OptIn(ExperimentalMaterial3Api)`). Inner padding is applied to a
  Box, and the content receives `Modifier.fillMaxSize()`.
- **Screens.** ViewModels live in the same file as their screen. Each has a `companion val Factory`
  built with `viewModelFactory { initializer { … this[APPLICATION_KEY] as TemplateApp … } }`.

  | File | ViewModel | What it does |
  |---|---|---|
  | `HomeScreen(onNavigate: (Any) -> Unit)` | – | `LazyColumn` of `ElevatedCard` + `ListItem` entries |
  | `DynamicUiDemoScreen(onBack)` | – | private `demoSchema` built with `uiSchema { … }`; actions show a snackbar |
  | `ShowcaseScreen(onBack)` | – | hosts `ComponentShowcase` |
  | `NetworkDemoScreen(onBack, vm)` | `NetworkViewModel(api)` | state class `NetworkUiState`; `runGet()` → `https://jsonplaceholder.typicode.com/todos/1` into `@Serializable Todo`; `runPost()` → `https://httpbin.org/post` with `EchoRequest`, response decoded as `JsonObject`; `runUbus()` → `OpenWrtUbusClient.login` + `call("system","board")` |
  | `WebhookDemoScreen(onBack, vm)` | `WebhookViewModel(app, logs, api) : AndroidViewModel` | `status`, `recentLogs`, `testResult`, `localIps`; `start(port, secret, ntfyUrl)`, `stop()`, `sendTest(port, secret)` (POSTs to `http://127.0.0.1:$port/webhook`), `clearLogs()`; UI has a permission card, service controls, and a log list |
  | `DatabaseDemoScreen(onBack, vm)` | `DatabaseViewModel(repo)` | `rules`, `form: StateFlow<RuleForm>`; `onName/onMac/onMinutes`, `save()`, `toggle(rule, enabled)`, `delete(rule)`, `purgeExpired()` |

---

## 7. Tests (`app/src/test`, JVM only, JUnit 4, `runBlocking`)

| File | Covers |
|---|---|
| `UiSchemaTest` | validators; empty strings passing optional validators; DSL IDs are unique; `validate()` returns only failing keys |
| `JsonRpcClientTest` | uses Ktor `MockEngine` + `ApiClient(engine = engine, enableLogging = false)`: ubus login request shape and token storage; status 6 → `UbusException`; JSON-RPC error → `JsonRpcException`; HTTP 500 → failed `Result` / `UiState.Error` |
| `WebhookParsingTest` | `WebhookPayload` default title; `parseNtfyMessage` (message / keepalive / invalid); `parsePayloadOrText`; `backoffMillis`; `normalizeMac`; `isExpired` |

- There's no Robolectric and no instrumented tests. Compose UI isn't unit tested.
- Keep logic in pure functions (as in `UiSchema.validate` and `parseNtfyMessage`) so it can be tested on the JVM.

---

## 8. Scripts & CI

- **`scripts/validate.sh [--fast]`**
  - Starts by checking for JDK 17 or newer and for an SDK (`ANDROID_HOME` / `ANDROID_SDK_ROOT` /
    `sdk.dir` in `local.properties`); exits 2 if either is missing.
  - Steps: fast mode runs `compileDebugKotlin`; full mode runs `compileDebugKotlin lintDebug testDebugUnitTest`.
  - Each step runs as a separate `./gradlew --console=plain <task>`. All steps run even if one
    fails, then a summary is printed. Exits 1 if any step failed.
  - Reports: `app/build/reports/lint-results-debug.html`, `app/build/reports/tests/testDebugUnitTest/index.html`.
- **`scripts/build.sh [--debug-only|--release-only]`** runs `assembleDebug` / `assembleRelease`.
  It's signed only when all four env vars are set and the keystore file exists. It copies
  `dist/android-template-<versionName>-<shortsha>-{debug|release|release-unsigned}.apk`.
- **`.github/workflows/android-build.yml`**
  - Triggers: push to `main`, and `workflow_dispatch`.
  - Steps: ubuntu-latest, Temurin 17, `gradle/actions/setup-gradle@v4`, `chmod +x`, `scripts/validate.sh`,
    upload `app/build/reports/` (always), decode `KEYSTORE_BASE64` to `$RUNNER_TEMP/release.keystore`
    and export `KEYSTORE_PATH` (only if the secret is set), `scripts/build.sh`, upload the
    `app-debug` (`dist/*-debug.apk`) and `app-release` (`dist/*-release*.apk`) artifacts, then delete the keystore.
  - Secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- **`.vscode/tasks.json`:** the Windows shell is `C:\Program Files\Git\bin\bash.exe`. Tasks:
  "Validate (fast…)" (default test task), "Validate (full…)", "Build APKs…" (default build task),
  "Install & launch debug APK (adb)". An inline problem matcher parses `^e: file:///…:line:col msg`.

---

## 9. Conventions (follow these when editing)

1. **Comments on everything.** KDoc on every class and public function, with legacy mappings where useful. Match the existing tone: short and practical.
2. **`core/` stays portable.**
   - No imports from `demo/`, no `com.example.template.R`, no DI annotations.
   - Pass Context, icons, and URLs in as parameters.
   - Communicate across packages with `Flow`, `StateFlow`, `SharedFlow`, or callbacks.
3. **Errors as values.** Network and repository APIs return `Result<T>`. Wrap suspend work in
   `resultOf { }`, not `runCatching`. The UI converts results with `toUiState()`.
4. **State.**
   - ViewModels expose `StateFlow`: a private `MutableStateFlow` plus `asStateFlow()`, updated with `_state.update { it.copy(...) }`.
   - Composables collect with `collectAsStateWithLifecycle()`.
   - Room Flows become state via `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)`.
5. **Compose.**
   - Stateless composables take a `modifier: Modifier = Modifier` parameter.
   - Hoist state. Use `rememberSaveable` for user input that should survive rotation.
   - Lazy lists need `key = { it.id }`.
   - For optional composable slots, use `if (x != null) { { Text(x) } } else null`, **not** `x?.let { { … } }`.
     The `?.let` form loses the `@Composable` type and fails to compile.
6. **JSON.** DTOs are `@Serializable` data classes with defaults for optional fields. Use the shared
   `ApiClient.json` config.
7. **Threading.** Socket binds and blocking I/O run on `Dispatchers.IO`. Room and Ktor `suspend` functions already move off the main thread.
8. **Dependencies.**
   - Add the library to `libs.versions.toml` first, then add `implementation(libs.x.y)`.
   - Never hard-code versions in `build.gradle.kts`.
   - Update the matching row in `TEMPLATE_INDEX.md`.
9. **Docs sync.** When you add or rename a public API or file, update **this file** (§1, §5, §6),
   `TEMPLATE_INDEX.md` (catalog row), and `README.md` (component section).
10. **Git.** Don't commit unless the user asks. Never commit `local.properties`, keystores, or `dist/`.

---

## 10. Recipes

**Add a new demo screen**
1. Create `demo/screens/FooScreen.kt` with `@Composable fun FooScreen(onBack: () -> Unit)`, using
   `DemoScaffold(title = "Foo", onBack = onBack) { modifier -> … }`.
2. In `AppNavHost.kt`, add `@Serializable object FooRoute` and `composable<FooRoute> { FooScreen(onBack = back) }`.
3. Add a `DemoEntry(...)` to the `entries` list in `HomeScreen.kt`. Icons must come from icons-core.

**Add a route with arguments:** `@Serializable data class DetailRoute(val id: Long)`, then
`navController.navigate(DetailRoute(5))`, and in the destination:
`composable<DetailRoute> { entry -> val args = entry.toRoute<DetailRoute>() }`
(import `androidx.navigation.toRoute`).

**Add a REST endpoint:** define a `@Serializable` DTO, then call `api.get<Dto>("path")` or
`api.post<Resp, Req>("path", body)` from a ViewModel inside `viewModelScope.launch`, and store
`result.toUiState()` in state.

**Add a Room table**
1. Create `core/database/entity/FooEntity.kt` (`@Entity`) and `dao/FooDao.kt` (`@Dao`, Flow reads and suspend writes).
2. Register the entity in `@Database(entities = …)`, add `abstract fun fooDao()`, and bump `version` to 2.
3. Add a `Migration(1, 2)` via `.addMigrations(...)`. Otherwise the destructive fallback wipes the data.
4. Add a repository and expose it from `TemplateApp`.

**Add a webhook route:** in `LocalWebhookServer.webhookModule()`, add a `post("/foo") { … }` inside
`routing { }`. Reuse the secret check, and call `onPayload` or a new callback parameter.

**Persist webhook events elsewhere:** collect `WebhookService.events` in Application (or any
long-lived scope). Don't add database code to `WebhookService`.

**Allow a new LAN host for HTTP:** add
`<domain includeSubdomains="false">192.168.50.10</domain>` to `res/xml/network_security_config.xml`.

**Rename the package / app:**
1. Change `namespace` and `applicationId` in `app/build.gradle.kts`.
2. Move `app/src/{main,test}/java/com/example/template` to the new path.
3. Update every `package` and `import` line.
4. Update the manifest's `.demo.TemplateApp` / `.demo.MainActivity` / `.core.webhook.WebhookService`
   if their relative paths change.
5. Update the `adb shell am start -n …` task in `.vscode/tasks.json`.
6. Update `ACTION_STOP` in `WebhookService` (cosmetic).

**Copy a feature into another project:** use the catalog in `TEMPLATE_INDEX.md` (files + toml
keys + manifest) and the dependency graph in §2.

---

## 11. Known pitfalls & gotchas

| Pitfall | Why / fix |
|---|---|
| Nested `LazyColumn` in a `LazyColumn` crashes | `DynamicRenderer` renders nested `VerticalList` as a `Column`; keep it that way |
| `ApiClient` used for SSE/WebSocket times out | Its HttpTimeout (15 s) kills streams; use `RemoteEventListener.defaultStreamingClient()` (CIO `requestTimeout = 0`) |
| `send()` inside `webSocket {}` | Sends to the server; use the `this@reconnecting.send` label to emit into the flow |
| `runCatching` around suspend calls | Swallows cancellation; use `resultOf` |
| Starting `WebhookService` from the background | Throws `ForegroundServiceStartNotAllowedException` on Android 12+; start it from visible UI only |
| `START_STICKY` on the service | Intentionally `START_NOT_STICKY` (see §5.14) |
| `NotificationManagerCompat.notify` lint error | We use the platform manager and catch `SecurityException`; keep that |
| Cleartext blocked for a LAN IP | No CIDR support; add the exact IP |
| `targetSdk 35` ⇒ edge-to-edge enforced | Always put content inside `Scaffold` (`DemoScaffold`) and apply `innerPadding` |
| Room schema change crash | Bump the version; dev builds wipe data (`fallbackToDestructiveMigration`) |
| Room DAO default args | Don't add them (generated Java impl) |
| Icons not found | Only `material-icons-core` is a dependency |
| Ktor server on Android | `watchPaths = emptyList()` avoids JVM-only auto-reload; packaging excludes are required; slf4j may log a "no providers" warning (harmless) |
| JDK version | Gradle 8.11.1 needs JDK 17–23 to run; the owner's default `java` is 1.8 and JDK 26 is too new. A JDK 21 exists under the owner's Downloads folder |
| CRLF in shell scripts | `.gitattributes` forces LF for `gradlew` and `*.sh` |
| Lint version checks | Version-freshness checks are disabled in `lint {}` so the template's CI doesn't fail as versions age |

---

## 12. Requirements traceability (PROMPT.md → implementation)

| Requirement | Where |
|---|---|
| Kotlin + Compose M3, light/dark, Navigation Compose | `core/ui/theme/Theme.kt`, `demo/navigation/AppNavHost.kt` |
| Local Kotlin-driven dynamic UI (LazyColumn/LazyRow, cards, buttons w/ callbacks, toggles, validated inputs) | `core/ui/dynamic/*` |
| Component showcase (dialogs, bottom sheets, snackbars, state hoisting) | `core/ui/showcase/ComponentShowcase.kt` |
| Cleartext for LAN, HTTPS for internet | `res/xml/network_security_config.xml` (exact IPs; CIDR is impossible on Android) |
| ApiClient GET/POST + Result/UiState | `core/network/ApiClient.kt`, `UiState.kt` |
| JSON-RPC 2.0 for OpenWrt `/ubus` with custom headers/auth | `JsonRpcClient.kt` (`headersProvider`), `OpenWrtUbusClient.kt` |
| Ktor CIO server in an Android 14 FGS, `POST /webhook` → notifications | `LocalWebhookServer.kt`, `WebhookService.kt`, manifest `specialUse` |
| Remote SSE/WebSocket listener inside the service | `RemoteEventListener.kt`, started by `WebhookService` |
| NotificationHelper with High-Priority + Background channels | `NotificationHelper.kt` |
| Compose POST_NOTIFICATIONS handling | `NotificationPermission.kt` |
| Room with Flow; `WebhookLogEntity`, `RouterRuleEntity` (name, MAC, duration/expiry) | `core/database/*` |
| `validate.sh` (`--fast` / default), `build.sh`, VS Code tasks, GitHub Actions | `scripts/`, `.vscode/tasks.json`, `.github/workflows/android-build.yml` |
| `TEMPLATE_INDEX.md` catalog | root |
| Demo app wiring all modules | `demo/` |
