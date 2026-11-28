package com.example.template.core.webhook

import com.example.template.core.database.repository.RouterRuleRepository
import com.example.template.core.database.entity.RouterRuleEntity
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Payload parsing for LAN + remote listeners, plus small database helpers. */
class WebhookParsingTest {

    @Test
    fun `webhook payload defaults title when omitted`() {
        val payload = Json { ignoreUnknownKeys = true }.decodeFromString(WebhookPayload.serializer(), """{"message":"hi","extra":1}""")
        assertEquals("Webhook", payload.title)
        assertEquals("hi", payload.message)
    }

    @Test
    fun `ntfy message events become payloads, keepalives are ignored`() {
        val msg = RemoteEventListener.parseNtfyMessage(
            """{"id":"x","time":1,"event":"message","topic":"alerts","title":"Door","message":"Opened"}""",
        )
        assertEquals(WebhookPayload(title = "Door", message = "Opened", source = "ntfy"), msg)
        assertNull(RemoteEventListener.parseNtfyMessage("""{"id":"y","time":2,"event":"keepalive","topic":"alerts"}"""))
        assertNull(RemoteEventListener.parseNtfyMessage("not json"))
    }

    @Test
    fun `websocket frames fall back to plain text`() {
        assertEquals("Build", RemoteEventListener.parsePayloadOrText("""{"title":"Build","message":"ok"}""").title)
        assertEquals("plain text", RemoteEventListener.parsePayloadOrText("plain text").message)
    }

    @Test
    fun `backoff grows exponentially and is capped`() {
        assertEquals(1_000L, RemoteEventListener.backoffMillis(0))
        assertEquals(4_000L, RemoteEventListener.backoffMillis(2))
        assertEquals(60_000L, RemoteEventListener.backoffMillis(20))
    }

    @Test
    fun `mac normalisation and rule expiry`() {
        assertEquals("AA:BB:CC:DD:EE:FF", RouterRuleRepository.normalizeMac("aa-bb-cc-dd-ee-ff"))
        assertNull(RouterRuleRepository.normalizeMac("zz:bb:cc:dd:ee:ff"))

        val rule = RouterRuleEntity(deviceName = "TV", macAddress = "AA:BB:CC:DD:EE:FF", blockDurationMinutes = 1, expiresAt = 1_000)
        assertTrue(rule.isExpired(now = 1_000))
        assertFalse(rule.isExpired(now = 999))
        assertFalse(rule.copy(expiresAt = null).isExpired(now = Long.MAX_VALUE))
    }
}
