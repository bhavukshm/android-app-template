package com.example.template.core.network

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Thrown when ubus returns a non-zero status code (e.g. 6 = permission denied, 4 = not found). */
class UbusException(val code: Int) : Exception("ubus call failed with status $code (${describe(code)})") {
    companion object {
        /** Human-readable names for ubus status codes (from libubus `enum ubus_msg_status`). */
        fun describe(code: Int): String = when (code) {
            1 -> "invalid command"
            2 -> "invalid argument"
            3 -> "method not found"
            4 -> "not found"
            5 -> "no data"
            6 -> "permission denied (login or ACL)"
            7 -> "timeout"
            8 -> "not supported"
            9 -> "unknown error"
            10 -> "connection failed"
            else -> "unknown"
        }
    }
}

/**
 * OpenWrtUbusClient: talks to OpenWrt's `rpcd` via the `/ubus` JSON-RPC endpoint (uhttpd-mod-ubus).
 *
 * ubus wire format (always method "call", params is a 4-element array):
 * ```
 * {"jsonrpc":"2.0","id":1,"method":"call",
 *  "params":["<session>", "<object>", "<method>", { ...args }]}
 * -> {"jsonrpc":"2.0","id":1,"result":[0, { ...data }]}   // result[0] = ubus status, 0 = OK
 * ```
 *
 * Router prerequisites: `opkg install uhttpd-mod-ubus rpcd`; the login user needs an ACL in
 * /usr/share/rpcd/acl.d/ for the objects you call. Cleartext HTTP to the router IP must be allowed
 * in res/xml/network_security_config.xml (192.168.1.1 already is).
 *
 * ```kotlin
 * val ubus = OpenWrtUbusClient(api, "http://192.168.1.1")
 * ubus.login("root", "password").getOrThrow()
 * val board: JsonObject = ubus.call("system", "board").getOrThrow()
 * ```
 */
class OpenWrtUbusClient(
    api: ApiClient,
    routerBaseUrl: String = "http://192.168.1.1",
    extraHeaders: () -> Map<String, String> = { emptyMap() },
) {
    private val rpc = JsonRpcClient(api, routerBaseUrl.trimEnd('/') + "/ubus", extraHeaders)

    /** Current session token. Starts as the anonymous session (only `session.login` is allowed). */
    @Volatile
    var sessionToken: String = ANONYMOUS_SESSION
        private set

    /** Logs in via `session.login` and stores the returned `ubus_rpc_session` token. */
    suspend fun login(username: String, password: String): Result<String> =
        callWithSession(
            session = ANONYMOUS_SESSION,
            obj = "session",
            method = "login",
            args = buildJsonObject {
                put("username", username)
                put("password", password)
            },
        ).mapCatching { data ->
            val token = data["ubus_rpc_session"]?.jsonPrimitive?.content
                ?: error("Login response missing ubus_rpc_session")
            sessionToken = token
            token
        }

    /**
     * Calls `<obj>.<method>` with [args] using the stored session token.
     * Examples: ("system","board"), ("system","info"), ("luci-rpc","getHostHints"),
     * ("uci","get", {"config":"firewall"}).
     */
    suspend fun call(obj: String, method: String, args: JsonObject = JsonObject(emptyMap())): Result<JsonObject> =
        callWithSession(sessionToken, obj, method, args)

    /** Lists objects/methods visible to this session (`ubus list` equivalent). */
    suspend fun list(pattern: String = "*"): Result<JsonObject> =
        rpc.call(
            method = "list",
            params = buildJsonArray {
                add(JsonPrimitive(sessionToken))
                add(JsonPrimitive(pattern))
            },
        ).mapCatching { it.jsonObject }

    /** Clears the stored token (the router-side session expires on its own after its timeout). */
    fun logout() {
        sessionToken = ANONYMOUS_SESSION
    }

    private suspend fun callWithSession(
        session: String,
        obj: String,
        method: String,
        args: JsonObject,
    ): Result<JsonObject> {
        val params: JsonArray = buildJsonArray {
            add(JsonPrimitive(session))
            add(JsonPrimitive(obj))
            add(JsonPrimitive(method))
            add(args)
        }
        return rpc.call("call", params).mapCatching { result -> parseUbusResult(result.jsonArray) }
    }

    companion object {
        /** 32 zeros: the well-known unauthenticated ubus session id. */
        const val ANONYMOUS_SESSION = "00000000000000000000000000000000"

        /** Splits `[status, data?]` and throws [UbusException] on non-zero status. */
        internal fun parseUbusResult(result: JsonArray): JsonObject {
            val status = result.firstOrNull()?.jsonPrimitive?.int ?: error("Empty ubus result")
            if (status != 0) throw UbusException(status)
            return result.getOrNull(1)?.jsonObject ?: JsonObject(emptyMap())
        }
    }
}
