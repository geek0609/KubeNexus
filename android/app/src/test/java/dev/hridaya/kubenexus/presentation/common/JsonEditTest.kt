package dev.hridaya.kubenexus.presentation.common

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class JsonEditTest {

    private val doc = Json.parseToJsonElement("""{"a":{"x":1,"y":2},"list":[10,20,30],"z":"s"}""")

    private fun json(text: String) = Json.parseToJsonElement(text)

    @Test
    fun `replaces a nested value and keeps key order`() {
        val edited = doc.modify(listOf("a", "x")) { JsonPrimitive(9) }

        assertEquals(json("""{"a":{"x":9,"y":2},"list":[10,20,30],"z":"s"}"""), edited)
        assertEquals(listOf("a", "list", "z"), (edited as JsonObject).keys.toList())
    }

    @Test
    fun `removes a key and an array item`() {
        assertEquals(
            json("""{"a":{"y":2},"list":[10,20,30],"z":"s"}"""),
            doc.modify(listOf("a", "x")) { null },
        )
        assertEquals(
            json("""{"a":{"x":1,"y":2},"list":[10,30],"z":"s"}"""),
            doc.modify(listOf("list", "1")) { null },
        )
    }

    @Test
    fun `a path that leads nowhere changes nothing`() {
        assertEquals(doc, doc.modify(listOf("missing", "x")) { JsonPrimitive(1) })
        assertEquals(doc, doc.modify(listOf("list", "7")) { null })
        assertEquals(doc, doc.modify(emptyList()) { null })
    }
}
