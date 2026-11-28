package com.example.template.core.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests ApiClient + JsonRpcClient + OpenWrtUbusClient against Ktor's MockEngine (no real network).
 * Legacy mapping: MockEngine plays the role of OkHttp's MockWebServer.
 */
class JsonRpcClientTest {

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    @Test
    fun `ubus login sends JSON-RPC call and stores session token`() = runBlocking {
        var capturedBody = ""
        val engine = MockEngine { request ->
            capturedBody = request.body.toByteArray().decodeToString()
            respond(
                content = """{"jsonrpc":"2.0","id":1,"result":[0,{"ubus_rpc_session":"abc123","timeout":300}]}""",
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }
        val ubus = OpenWrtUbusClient(ApiClient(engine = engine, enableLogging = false), "http://192.168.1.1")

        val token = ubus.login("root", "secret").getOrThrow()

        assertEquals("abc123", token)
        assertEquals("abc123", ubus.sessionToken)
        val sent = Json.parseToJsonElement(capturedBody).jsonObject
        assertEquals("2.0", sent["jsonrpc"]!!.jsonPrimitive.content)
        assertEquals("call", sent["method"]!!.jsonPrimitive.content)
        val params = sent["params"]!!.jsonArray
        assertEquals(OpenWrtUbusClient.ANONYMOUS_SESSION, params[0].jsonPrimitive.content)
        assertEquals("session", params[1].jsonPrimitive.content)
        assertEquals("login", params[2].jsonPrimitive.content)
    }

    @Test
    fun `non-zero ubus status becomes UbusException`() = runBlocking {
        val engine = MockEngine { respond("""{"jsonrpc":"2.0","id":1,"result":[6]}""", HttpStatusCode.OK, jsonHeaders) }
        val ubus = OpenWrtUbusClient(ApiClient(engine = engine, enableLogging = false))

        val error = ubus.call("system", "board").exceptionOrNull()

        assertTrue(error is UbusException)
        assertEquals(6, (error as UbusException).code)
    }

    @Test
    fun `JSON-RPC error object becomes JsonRpcException`() = runBlocking {
        val engine = MockEngine {
            respond("""{"jsonrpc":"2.0","id":1,"error":{"code":-32601,"message":"Method not found"}}""", HttpStatusCode.OK, jsonHeaders)
        }
        val rpc = JsonRpcClient(ApiClient(engine = engine, enableLogging = false), "http://example.test/rpc")

        val error = rpc.call("nope").exceptionOrNull()

        assertTrue(error is JsonRpcException)
        assertEquals(-32601, (error as JsonRpcException).error.code)
    }

    @Test
    fun `HTTP errors surface as failed Result, not exceptions`() = runBlocking {
        val engine = MockEngine { respond("boom", HttpStatusCode.InternalServerError) }
        val api = ApiClient(engine = engine, enableLogging = false)

        val result = api.get<String>("http://example.test/x")

        assertTrue(result.isFailure)
        assertTrue(result.toUiState() is UiState.Error)
    }
}
