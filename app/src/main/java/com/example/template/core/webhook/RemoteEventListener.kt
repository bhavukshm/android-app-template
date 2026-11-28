package com.example.template.core.webhook

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.sse.SSE
import io.ktor.client.plugins.sse.sse
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.header
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.Closeable

/**
 * RemoteEventListener: subscribes to events over the INTERNET so notifications work when the phone
 * is not on the same LAN as the sender.
 *
 * Two transports, both exposed as cold `Flow`s that auto-reconnect with exponential backoff:
 *  - [ntfyEvents]: Server-Sent Events from an ntfy.sh topic (or self-hosted ntfy). Senders just do
 *    `curl -d "hello" ntfy.sh/my-secret-topic`.
 *  - [webSocketMessages]: raw text frames from any WebSocket server.
 *
 * Collection = connection: collecting the flow opens the socket; cancelling the collector's
 * coroutine closes it. (Legacy mapping: replaces an OkHttp WebSocketListener + manual reconnect
 * Handler.postDelayed loops.)
 *
 * ```kotlin
 * scope.launch { RemoteEventListener().ntfyEvents("https://ntfy.sh/my-topic").collect { notify(it) } }
 * ```
 */
class RemoteEventListener(
    /** Dedicated client: streaming connections must not inherit a short request timeout. */
    private val client: HttpClient = defaultStreamingClient(),
) : Closeable {

    /**
     * Streams messages from an ntfy topic via SSE (`<topicUrl>/sse`).
     * @param topicUrl e.g. "https://ntfy.sh/my-topic".
     * @param authToken optional ntfy access token for protected topics.
     */
    fun ntfyEvents(topicUrl: String, authToken: String? = null): Flow<WebhookEvent> = reconnecting("SSE $topicUrl") {
        client.sse(
            urlString = topicUrl.trimEnd('/') + "/sse",
            request = { authToken?.let { bearerAuth(it) } },
        ) {
            // `incoming` is a Flow<ServerSentEvent>; it completes when the server closes the stream.
            incoming.collect { event ->
                val data = event.data ?: return@collect
                parseNtfyMessage(data)?.let { payload ->
                    this@reconnecting.send(WebhookEvent(payload, WebhookChannel.SSE, rawJson = data))
                }
            }
        }
    }

    /**
     * Streams text frames from a WebSocket. Each frame is parsed as [WebhookPayload] JSON; non-JSON
     * frames become `WebhookPayload(message = text)`.
     */
    fun webSocketMessages(url: String, headers: Map<String, String> = emptyMap()): Flow<WebhookEvent> =
        reconnecting("WS $url") {
            client.webSocket(
                urlString = url,
                request = { headers.forEach { (key, value) -> header(key, value) } },
            ) {
                // `incoming` is a Channel<Frame>; the loop ends when the socket closes.
                for (frame in incoming) {
                    if (frame !is Frame.Text) continue
                    val text = frame.readText()
                    val payload = parsePayloadOrText(text)
                    // Explicit label: inside webSocket{}, a bare `send()` would send TO the server.
                    this@reconnecting.send(WebhookEvent(payload, WebhookChannel.WEBSOCKET, rawJson = text))
                }
            }
        }

    override fun close() = client.close()

    /**
     * Wraps a connect-and-read [block] in a loop: reconnect after errors or server-side close, with
     * exponential backoff (1s, 2s, 4s ... capped at 60s). Stops when the collector is cancelled.
     */
    private fun reconnecting(
        label: String,
        block: suspend ProducerScope<WebhookEvent>.() -> Unit,
    ): Flow<WebhookEvent> = channelFlow {
        var attempt = 0
        while (isActive) {
            try {
                Log.i(TAG, "Connecting $label")
                block()
                attempt = 0 // clean close: reset backoff
                Log.i(TAG, "$label closed by server")
            } catch (e: CancellationException) {
                throw e // collector cancelled -> stop for real
            } catch (e: Exception) {
                attempt++
                Log.w(TAG, "$label failed (attempt $attempt): ${e.message}")
            }
            delay(backoffMillis(attempt))
        }
    }

    companion object {
        private const val TAG = "RemoteEventListener"
        private val json = Json { ignoreUnknownKeys = true; isLenient = true }

        /** CIO client with SSE + WebSockets and no request timeout (0 = infinite for CIO). */
        fun defaultStreamingClient(): HttpClient = HttpClient(CIO) {
            engine { requestTimeout = 0 }
            install(SSE)
            install(WebSockets)
        }

        internal fun backoffMillis(attempt: Int): Long =
            (1_000L shl attempt.coerceIn(0, 6)).coerceAtMost(60_000L)

        /** ntfy JSON message (subset). See https://docs.ntfy.sh/subscribe/api/#json-message-format */
        @Serializable
        internal data class NtfyMessage(
            val event: String,
            val topic: String? = null,
            val title: String? = null,
            val message: String? = null,
        )

        /** Returns a payload for ntfy `message` events; null for `open` / `keepalive` events. */
        fun parseNtfyMessage(data: String): WebhookPayload? {
            val msg = runCatching { json.decodeFromString(NtfyMessage.serializer(), data) }.getOrNull() ?: return null
            if (msg.event != "message") return null
            return WebhookPayload(
                title = msg.title ?: msg.topic ?: "ntfy",
                message = msg.message.orEmpty(),
                source = "ntfy",
            )
        }

        /** Parses WebhookPayload JSON, falling back to treating the text as the message. */
        fun parsePayloadOrText(text: String): WebhookPayload =
            runCatching { json.decodeFromString(WebhookPayload.serializer(), text) }
                .getOrElse { WebhookPayload(title = "WebSocket", message = text) }
    }
}
