package com.example.template.core.webhook

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import com.example.template.core.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * WebhookService: an Android 14-compliant foreground service hosting
 *  1. [LocalWebhookServer] — receives `POST /webhook` on the LAN, and
 *  2. [RemoteEventListener] — optional ntfy SSE / WebSocket subscription for off-LAN delivery.
 * Each event becomes a high-priority notification AND is emitted on [events] so the app can persist
 * it (the demo app saves to Room in TemplateApp) — keeping this file free of database code.
 *
 * Android 14+ rules satisfied here:
 *  - Manifest declares `foregroundServiceType="specialUse"` + FOREGROUND_SERVICE_SPECIAL_USE.
 *  - `startForeground()` passes the matching ServiceInfo type and is called immediately in
 *    onStartCommand (must happen within ~10 s of startForegroundService()).
 *  - Started from the foreground UI (background FGS starts are restricted since Android 12).
 *
 * ```kotlin
 * WebhookService.start(context, port = 8080, ntfyTopicUrl = "https://ntfy.sh/my-topic")
 * WebhookService.status.collect { ... }     // observe running state
 * WebhookService.stop(context)
 * ```
 */
class WebhookService : Service() {

    // Service-scoped coroutines; SupervisorJob = one failing child doesn't cancel the others.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var server: LocalWebhookServer? = null
    private var serverConfig: Pair<Int, String?>? = null // (port, secret) the running server was built with
    private var remoteListener: RemoteEventListener? = null
    private var remoteJob: Job? = null
    private lateinit var notifications: NotificationHelper

    override fun onCreate() {
        super.onCreate()
        notifications = NotificationHelper(this, smallIcon = notificationIcon)
        notifications.createChannels()
    }

    /** Not a bound service (no AIDL/Binder) — communication happens via Intents + companion flows. */
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val port = intent?.getIntExtra(EXTRA_PORT, LocalWebhookServer.DEFAULT_PORT) ?: LocalWebhookServer.DEFAULT_PORT
        val secret = intent?.getStringExtra(EXTRA_SECRET)?.takeIf { it.isNotBlank() }
        val ntfyUrl = intent?.getStringExtra(EXTRA_NTFY_URL)?.takeIf { it.isNotBlank() }
        val wsUrl = intent?.getStringExtra(EXTRA_WEBSOCKET_URL)?.takeIf { it.isNotBlank() }

        // 1) Promote to foreground FIRST (Android kills the app if this is late).
        startForeground(
            NotificationHelper.SERVICE_NOTIFICATION_ID,
            notifications.buildServiceNotification("Webhook listener running", describe(port, ntfyUrl, wsUrl), stopPendingIntent()),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )

        // 2) (Re)start the LAN server off the main thread (socket bind = network I/O).
        scope.launch {
            try {
                val config = port to secret
                if (server == null || serverConfig != config) {
                    server?.stop()
                    serverConfig = config
                    server = LocalWebhookServer(port, secret) { payload, raw ->
                        handleEvent(WebhookEvent(payload, WebhookChannel.LAN, raw))
                    }.also { it.start() }
                }
                _status.update { it.copy(isRunning = true, port = port, error = null) }
            } catch (e: Exception) {
                Log.e(TAG, "Server failed to start", e)
                _status.update { it.copy(isRunning = false, error = "Server failed: ${e.message}") }
            }
        }

        // 3) (Re)start the optional remote listener.
        remoteJob?.cancel()
        remoteListener?.close()
        remoteListener = null
        if (ntfyUrl != null || wsUrl != null) {
            val listener = RemoteEventListener().also { remoteListener = it }
            remoteJob = scope.launch {
                val flow = if (ntfyUrl != null) listener.ntfyEvents(ntfyUrl) else listener.webSocketMessages(wsUrl!!)
                flow.collect { handleEvent(it) }
            }
        }
        _status.update { it.copy(remoteUrl = ntfyUrl ?: wsUrl) }

        // NOT_STICKY: a system-restarted FGS would be a background FGS start, which Android 14+ may reject.
        return START_NOT_STICKY
    }

    /** Common sink for LAN + remote events: notify the user and broadcast in-process. */
    private fun handleEvent(event: WebhookEvent) {
        notifications.showAlert(event.payload.title, event.payload.message)
        _events.tryEmit(event)
        _status.update { it.copy(receivedCount = it.receivedCount + 1) }
    }

    override fun onDestroy() {
        remoteJob?.cancel()
        remoteListener?.close()
        server?.stop()
        server = null
        scope.cancel()
        _status.value = Status()
        super.onDestroy()
    }

    private fun stopPendingIntent(): PendingIntent = PendingIntent.getService(
        this, 0,
        Intent(this, WebhookService::class.java).setAction(ACTION_STOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun describe(port: Int, ntfyUrl: String?, wsUrl: String?): String = buildString {
        append("LAN :$port/webhook")
        if (ntfyUrl != null) append(" • ntfy")
        if (wsUrl != null) append(" • WebSocket")
    }

    /** Snapshot of the service state for the UI. */
    data class Status(
        val isRunning: Boolean = false,
        val port: Int? = null,
        val remoteUrl: String? = null,
        val receivedCount: Int = 0,
        val error: String? = null,
    )

    companion object {
        private const val TAG = "WebhookService"
        private const val ACTION_STOP = "com.example.template.webhook.STOP"
        private const val EXTRA_PORT = "port"
        private const val EXTRA_SECRET = "secret"
        private const val EXTRA_NTFY_URL = "ntfy_url"
        private const val EXTRA_WEBSOCKET_URL = "websocket_url"

        /** Set this once (e.g. in Application.onCreate) to use your own monochrome status-bar icon. */
        @JvmStatic
        var notificationIcon: Int = android.R.drawable.stat_notify_chat

        // Process-wide observable state. StateFlow ~ LiveData that always has a value;
        // SharedFlow ~ a stream of one-off events (like a SingleLiveEvent, but correct).
        private val _status = MutableStateFlow(Status())
        val status: StateFlow<Status> = _status.asStateFlow()

        private val _events = MutableSharedFlow<WebhookEvent>(extraBufferCapacity = 64)
        val events: SharedFlow<WebhookEvent> = _events.asSharedFlow()

        /** Starts (or reconfigures) the service. Call from a visible Activity/composable. */
        fun start(
            context: Context,
            port: Int = LocalWebhookServer.DEFAULT_PORT,
            sharedSecret: String? = null,
            ntfyTopicUrl: String? = null,
            webSocketUrl: String? = null,
        ) {
            val intent = Intent(context, WebhookService::class.java)
                .putExtra(EXTRA_PORT, port)
                .putExtra(EXTRA_SECRET, sharedSecret)
                .putExtra(EXTRA_NTFY_URL, ntfyTopicUrl)
                .putExtra(EXTRA_WEBSOCKET_URL, webSocketUrl)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WebhookService::class.java))
        }
    }
}
