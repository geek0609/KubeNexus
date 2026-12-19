package dev.hridaya.kubenexus.presentation.common

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class FieldChangeTest {

    private fun diff(before: String, after: String) =
        diffJson(Json.parseToJsonElement(before), Json.parseToJsonElement(after))

    @Test
    fun `no changes when equal`() {
        assertEquals(emptyList<FieldChange>(), diff("""{"a":{"b":1}}""", """{"a":{"b":1}}"""))
    }

    @Test
    fun `reports changed, added and removed values by path`() {
        val changes = diff(
            """{"spec":{"parallelism":1,"suspend":false},"metadata":{"labels":{"old":"x"}}}""",
            """{"spec":{"parallelism":2,"suspend":false},"metadata":{"labels":{"new":"y"}}}""",
        )

        assertEquals(
            listOf(
                FieldChange("spec.parallelism", "1", "2"),
                FieldChange("metadata.labels.old", "\"x\"", null),
                FieldChange("metadata.labels.new", null, "\"y\""),
            ),
            changes,
        )
    }

    @Test
    fun `compares lists by position`() {
        val changes = diff("""{"c":[{"image":"a"},{"image":"b"}]}""", """{"c":[{"image":"a2"}]}""")

        assertEquals(
            listOf(
                FieldChange("c[0].image", "\"a\"", "\"a2\""),
                FieldChange("c[1]", "{\"image\":\"b\"}", null),
            ),
            changes,
        )
    }

    @Test
    fun `a value that changes type is one change`() {
        assertEquals(
            listOf(FieldChange("a", "1", "\"1\"")),
            diff("""{"a":1}""", """{"a":"1"}"""),
        )
    }
}
