package com.example.template.core.webhook

import kotlinx.serialization.Serializable

/**
 * WebhookPayload: the JSON body accepted by `POST /webhook` and produced by remote listeners.
 *
 * Example sender (Tampermonkey, which bypasses CORS via GM_xmlhttpRequest):
 * ```js
 * GM_xmlhttpRequest({
 *   method: "POST", url: "http://192.168.1.42:8080/webhook",
 *   headers: { "Content-Type": "application/json", "X-Webhook-Secret": "changeme" },
 *   data: JSON.stringify({ title: "Build done", message: "main is green" })
 * });
 * ```
 * Or from a terminal: `curl -X POST -H "Content-Type: application/json" -d '{"message":"hi"}' http://<ip>:8080/webhook`
 */
@Serializable
data class WebhookPayload(
    val title: String = "Webhook",
    val message: String,
    /** Optional sender tag ("tampermonkey", "slack", "ci"...). */
    val source: String? = null,
)

/** JSON reply from the local server so callers can confirm delivery. */
@Serializable
data class WebhookResponse(val ok: Boolean, val detail: String)

/** Where an event arrived from. Stored as text in WebhookLogEntity.source. */
enum class WebhookChannel(val tag: String) { LAN("lan"), SSE("sse"), WEBSOCKET("websocket") }

/** An event emitted by WebhookService to the rest of the app (see WebhookService.events). */
data class WebhookEvent(
    val payload: WebhookPayload,
    val channel: WebhookChannel,
    val rawJson: String? = null,
    val receivedAt: Long = System.currentTimeMillis(),
)
