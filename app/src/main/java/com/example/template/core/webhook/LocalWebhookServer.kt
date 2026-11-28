package com.example.template.core.webhook

import android.util.Log
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json

/**
 * LocalWebhookServer: an embedded HTTP server (Ktor + CIO engine) for receiving webhooks on the LAN.
 *
 * Legacy mapping: think NanoHTTPD, but coroutine-based. It's a plain class with start()/stop() — it
 * has no Android lifecycle of its own, so host it in a foreground service (see WebhookService) to
 * keep it alive when the app is in the background.
 *
 * Endpoints:
 *  - `GET  /`        -> "OK" health check
 *  - `POST /webhook` -> body = [WebhookPayload] JSON; optional `X-Webhook-Secret` header check
 *
 * ```kotlin
 * val server = LocalWebhookServer(port = 8080, sharedSecret = "changeme") { payload, raw -> notify(payload) }
 * server.start()   // call from a background thread / Dispatchers.IO
 * server.stop()
 * ```
 *
 * @param port TCP port (>1024; no root needed).
 * @param sharedSecret if non-null, requests must send `X-Webhook-Secret: <secret>` or get 401.
 * @param onPayload invoked for each valid payload, on a Ktor worker coroutine.
 */
class LocalWebhookServer(
    val port: Int = DEFAULT_PORT,
    private val sharedSecret: String? = null,
    private val onPayload: suspend (payload: WebhookPayload, rawJson: String) -> Unit,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Volatile
    private var server: EmbeddedServer<*, *>? = null

    val isRunning: Boolean get() = server != null

    /** Binds 0.0.0.0:[port] (all interfaces). Blocks briefly while binding — call off the main thread. */
    @Synchronized
    fun start() {
        if (server != null) return
        server = embeddedServer(
            factory = CIO,
            port = port,
            host = "0.0.0.0",
            watchPaths = emptyList(), // disables JVM auto-reload machinery that doesn't exist on Android
            module = { webhookModule() },
        ).start(wait = false)
        Log.i(TAG, "Webhook server listening on port $port")
    }

    /** Stops accepting connections, giving in-flight requests up to 1s to finish. */
    @Synchronized
    fun stop() {
        server?.stop(gracePeriodMillis = 1_000, timeoutMillis = 2_000)
        server = null
        Log.i(TAG, "Webhook server stopped")
    }

    /** Ktor "module": installs plugins and declares routes (like configuring a servlet + router). */
    private fun Application.webhookModule() {
        install(ContentNegotiation) { json(json) }

        // CORS lets browser `fetch()` calls from other origins reach us. Tampermonkey's
        // GM_xmlhttpRequest doesn't need it, but plain page scripts do.
        install(CORS) {
            anyHost()
            allowMethod(HttpMethod.Post)
            allowHeader(HttpHeaders.ContentType)
            allowHeader(SECRET_HEADER)
        }

        routing {
            get("/") { call.respondText("OK") }

            post("/webhook") {
                if (sharedSecret != null && call.request.headers[SECRET_HEADER] != sharedSecret) {
                    call.respond(HttpStatusCode.Unauthorized, WebhookResponse(false, "Missing or wrong $SECRET_HEADER"))
                    return@post
                }
                // Read raw text first so we can both log it and decode it.
                val raw = call.receiveText()
                val payload = try {
                    json.decodeFromString(WebhookPayload.serializer(), raw)
                } catch (e: Exception) {
                    call.respond(HttpStatusCode.BadRequest, WebhookResponse(false, "Invalid JSON: ${e.message}"))
                    return@post
                }
                onPayload(payload, raw)
                call.respond(HttpStatusCode.Accepted, WebhookResponse(true, "Delivered"))
            }
        }
    }

    companion object {
        const val DEFAULT_PORT = 8080
        const val SECRET_HEADER = "X-Webhook-Secret"
        private const val TAG = "LocalWebhookServer"
    }
}
