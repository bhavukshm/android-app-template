package com.example.template.core.network

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import java.io.Closeable

/**
 * ApiClient: a thin, reusable wrapper around a Ktor [HttpClient].
 *
 * Legacy mapping: this replaces Retrofit + OkHttp + Gson. Instead of declaring an interface with
 * `@GET` annotations, you call `api.get<MyDto>("path")` directly. JSON (de)serialization is done by
 * kotlinx.serialization at compile time (no reflection), so DTOs must be annotated `@Serializable`.
 *
 * Every call returns `Result<T>` (never throws, except on coroutine cancellation). Turn it into
 * UI state with `result.toUiState()`.
 *
 * ```kotlin
 * val api = ApiClient(baseUrl = "https://jsonplaceholder.typicode.com")
 * val todo: Result<Todo> = api.get("todos/1")
 * ```
 *
 * @param baseUrl prefix for relative paths. Absolute URLs (http/https) bypass it.
 * @param engine Ktor engine. CIO is pure-Kotlin; tests pass `MockEngine`.
 * @param defaultHeaders added to every request (e.g. API keys).
 * @param enableLogging logs request/response lines to Logcat (tag "ApiClient").
 * @param timeoutMillis whole-request timeout. Streaming (SSE/WebSocket) should use a separate client.
 */
class ApiClient(
    val baseUrl: String = "",
    engine: HttpClientEngine = CIO.create(),
    private val defaultHeaders: Map<String, String> = emptyMap(),
    enableLogging: Boolean = true,
    timeoutMillis: Long = 15_000,
) : Closeable {

    /** Shared JSON config: tolerant of extra/missing fields, which real APIs always have. */
    val json: Json = Json {
        ignoreUnknownKeys = true   // server adds a field -> don't crash
        isLenient = true
        explicitNulls = false      // omit nulls when encoding request bodies
        encodeDefaults = true      // include default values (e.g. jsonrpc = "2.0")
    }

    /** The underlying Ktor client. Public so advanced callers can use SSE, WebSockets, streaming... */
    val http: HttpClient = HttpClient(engine) {
        expectSuccess = true // non-2xx responses throw (ClientRequestException / ServerResponseException)

        install(ContentNegotiation) { json(json) } // ~ Retrofit's GsonConverterFactory

        install(HttpTimeout) {
            requestTimeoutMillis = timeoutMillis
            connectTimeoutMillis = 10_000
        }

        if (enableLogging) {
            install(Logging) { // ~ OkHttp's HttpLoggingInterceptor
                level = LogLevel.INFO
                logger = object : Logger {
                    override fun log(message: String) {
                        Log.d("ApiClient", message)
                    }
                }
            }
        }
    }

    /**
     * HTTP GET returning a decoded body of type [T].
     *
     * `inline` + `reified` lets Kotlin keep the generic type at runtime so Ktor knows what to decode
     * (Java generics would have erased it; Retrofit solved this with interface reflection).
     */
    suspend inline fun <reified T> get(
        path: String,
        query: Map<String, Any?> = emptyMap(),
        headers: Map<String, String> = emptyMap(),
    ): Result<T> = resultOf {
        http.get(resolve(path)) {
            applyHeaders(headers)
            query.forEach { (key, value) -> parameter(key, value) }
        }.body<T>()
    }

    /** HTTP POST sending [body] as JSON and decoding the response as [T]. */
    suspend inline fun <reified T, reified B> post(
        path: String,
        body: B,
        headers: Map<String, String> = emptyMap(),
    ): Result<T> = resultOf {
        http.post(resolve(path)) {
            applyHeaders(headers)
            contentType(ContentType.Application.Json)
            setBody(body)
        }.body<T>()
    }

    /** Joins [baseUrl] and [path] unless [path] is already absolute. */
    fun resolve(path: String): String =
        if (path.startsWith("http://") || path.startsWith("https://") || baseUrl.isBlank()) path
        else baseUrl.trimEnd('/') + "/" + path.trimStart('/')

    /** Adds default + per-call headers. Per-call headers win on conflict. */
    fun io.ktor.client.request.HttpRequestBuilder.applyHeaders(extra: Map<String, String>) {
        (defaultHeaders + extra).forEach { (key, value) -> header(key, value) }
    }

    /** Releases sockets/threads. Call when the owner (e.g. Application) is done with the client. */
    override fun close() = http.close()
}
