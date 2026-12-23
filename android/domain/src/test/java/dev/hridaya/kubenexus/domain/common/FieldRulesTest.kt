package dev.hridaya.kubenexus.domain.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FieldRulesTest {

    @Test
    fun `an object's name is a dns1035 label`() {
        listOf("a", "a-b-c", "web2", "a".repeat(63)).forEach { assertNull(it, nameError(it)) }
        listOf("Web_Server", "-nginx", "nginx-", "2web").forEach { assertNotNull(it, nameError(it)) }
        assertEquals("Name is required", nameError(" "))
        assertEquals("Must be 63 characters or fewer", nameError("a".repeat(64)))
    }

    @Test
    fun `a namespace is a dns1123 label and may start with a digit`() {
        listOf("team-42", "42").forEach { assertNull(it, namespaceError(it)) }
        listOf("-team", "Team").forEach { assertNotNull(it, namespaceError(it)) }
        assertEquals("Namespace is required", namespaceError(""))
        assertEquals("Must be 63 characters or fewer", namespaceError("a".repeat(64)))
    }

    @Test
    fun `an image cannot contain spaces`() {
        assertNull(imageError("registry.example.com/nginx:1.27"))
        assertEquals("Image cannot contain spaces", imageError("my registry/nginx"))
        assertEquals("Image is required", imageError(" "))
    }

    @Test
    fun `a number says whether it is missing, not a number or out of range`() {
        assertNull(numberError("Port", "1", PORTS))
        assertNull(numberError("Port", " 65535 ", PORTS))
        assertEquals("Port is required", numberError("Port", "", PORTS))
        assertEquals("Port must be a whole number", numberError("Port", "http", PORTS))
        listOf("-1", "0", "65536").forEach {
            assertEquals("Port must be between 1 and 65535", numberError("Port", it, PORTS))
        }
    }

    @Test
    fun `an empty field is only reported when every field is required`() {
        val name = ""
        fun errors(requireAll: Boolean) = fieldErrors(requireAll) {
            check("name", name, ::nameError)
            check("image", "my image", ::imageError)
        }

        assertEquals(setOf("image"), errors(requireAll = false).keys)
        assertEquals(setOf("name", "image"), errors(requireAll = true).keys)
    }
}
