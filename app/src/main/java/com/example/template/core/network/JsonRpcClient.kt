package com.example.template.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import java.util.concurrent.atomic.AtomicInteger

// ---------------------------------------------------------------------------------------------
// JSON-RPC 2.0 wire models (https://www.jsonrpc.org/specification)
// ---------------------------------------------------------------------------------------------

/** A JSON-RPC request: `{"jsonrpc":"2.0","id":1,"method":"...","params":...}`. */
@Serializable
data class JsonRpcRequest(
    val jsonrpc: String = "2.0",
    val id: Int,
    val method: String,
    /** Array or object, depending on the server. Null is omitted from the JSON. */
    val params: JsonElement? = null,
)

/** The `error` member of a failed JSON-RPC response. */
@Serializable
data class JsonRpcError(
    val code: Int,
    val message: String,
    val data: JsonElement? = null,
)

/** A JSON-RPC response: exactly one of [result] / [error] is set. */
@Serializable
data class JsonRpcResponse(
    val jsonrpc: String = "2.0",
    val id: JsonElement? = null,
    val result: JsonElement? = null,
    val error: JsonRpcError? = null,
)

/** Thrown (inside a failed Result) when the server returns a JSON-RPC `error` object. */
class JsonRpcException(val error: JsonRpcError) :
    Exception("JSON-RPC error ${error.code}: ${error.message}")

/**
 * JsonRpcClient: generic JSON-RPC 2.0 over HTTP POST, built on [ApiClient].
 *
 * @param api the HTTP client to use.
 * @param endpoint absolute URL or path relative to `api.baseUrl` (e.g. "http://192.168.1.1/ubus").
 * @param headersProvider called per request, so auth tokens can change over time
 *   (e.g. `{ mapOf("Authorization" to "Bearer $token") }`).
 *
 * ```kotlin
 * val rpc = JsonRpcClient(api, "https://example.com/rpc")
 * val sum: Result<Int> = rpc.callTyped("add", buildJsonArray { add(1); add(2) })
 * ```
 */
class JsonRpcClient(
    private val api: ApiClient,
    private val endpoint: String,
    private val headersProvider: () -> Map<String, String> = { emptyMap() },
) {
    private val nextId = AtomicInteger(1) // thread-safe incrementing request id

    /** Performs a call and returns the raw `result` JSON. */
    suspend fun call(method: String, params: JsonElement? = null): Result<JsonElement> {
        val request = JsonRpcRequest(id = nextId.getAndIncrement(), method = method, params = params)
        return api.post<JsonRpcResponse, JsonRpcRequest>(endpoint, request, headersProvider())
            .mapCatching { response ->
                response.error?.let { throw JsonRpcException(it) }
                response.result ?: error("JSON-RPC response had neither 'result' nor 'error'")
            }
    }

    /** Performs a call and decodes `result` into [T] (which must be @Serializable or a primitive). */
    suspend inline fun <reified T> callTyped(method: String, params: JsonElement? = null): Result<T> =
        call(method, params).mapCatching { apiJson().decodeFromJsonElement<T>(it) }

    /** Exposes the ApiClient's JSON config to the inline function above. */
    @PublishedApi
    internal fun apiJson() = api.json
}
