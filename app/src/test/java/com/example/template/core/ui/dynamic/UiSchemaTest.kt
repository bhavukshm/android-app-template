package com.example.template.core.ui.dynamic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** JVM unit tests for the pure (non-Compose) parts of the dynamic UI engine. */
class UiSchemaTest {

    @Test
    fun `validators accept valid and reject invalid input`() {
        assertEquals("Required", Validator.Required().validate("  "))
        assertNull(Validator.Email.validate("me@example.com"))
        assertEquals("Invalid email", Validator.Email.validate("not-an-email"))
        assertNull(Validator.Ipv4.validate("192.168.1.1"))
        assertEquals("Invalid IPv4 address", Validator.Ipv4.validate("256.1.1.1"))
        assertNull(Validator.MacAddress.validate("aa:bb:cc:dd:ee:ff"))
        assertEquals("Invalid MAC (AA:BB:CC:DD:EE:FF)", Validator.MacAddress.validate("aa:bb:cc"))
        assertNull(Validator.NumberRange(0, 10).validate("10"))
        assertEquals("Enter a number from 0 to 10", Validator.NumberRange(0, 10).validate("11"))
    }

    @Test
    fun `optional validators let empty strings through`() {
        assertNull(Validator.Email.validate(""))
        assertNull(Validator.MinLength(8).validate(""))
    }

    @Test
    fun `DSL builds nested tree with unique ids and validate reports failing keys only`() {
        val schema = uiSchema {
            text("Title")
            card(title = "Form") {
                input("name", "Name", validators = listOf(Validator.Required()))
                input("mac", "MAC", validators = listOf(Validator.MacAddress))
            }
            row { card(title = "A"); card(title = "B") }
        }

        val all = schema.flatten()
        assertEquals("ids must be unique", all.size, all.map { it.id }.toSet().size)
        assertEquals(2, all.filterIsInstance<TextInputNode>().size)

        val errors = schema.validate(mapOf("name" to "", "mac" to "AA:BB:CC:DD:EE:FF"))
        assertEquals(setOf("name"), errors.keys)
        assertTrue(schema.validate(mapOf("name" to "router", "mac" to "")).isEmpty())
    }
}
