package dev.hridaya.kubenexus.presentation.common

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * One value that differs between two versions of an object. [before] is null for something
 * added and [after] is null for something removed; both are JSON text, so a string is quoted.
 */
data class FieldChange(val path: String, val before: String?, val after: String?)

/**
 * The leaf-level differences from [before] to [after], keyed by a dotted path such as
 * `spec.template.spec.containers[0].image`. Any screen that saves an edited object can show
 * these: build both sides as JSON and pass them in.
 */
fun diffJson(before: JsonElement, after: JsonElement, path: String = ""): List<FieldChange> = when {
    before == after -> emptyList()

    before is JsonObject && after is JsonObject ->
        (before.keys + after.keys).flatMap { key ->
            val child = if (path.isEmpty()) key else "$path.$key"
            when {
                key !in before -> listOf(FieldChange(child, null, after.getValue(key).toString()))
                key !in after -> listOf(FieldChange(child, before.getValue(key).toString(), null))
                else -> diffJson(before.getValue(key), after.getValue(key), child)
            }
        }

    before is JsonArray && after is JsonArray ->
        (0 until maxOf(before.size, after.size)).flatMap { index ->
            val child = "$path[$index]"
            when {
                index >= before.size -> listOf(FieldChange(child, null, after[index].toString()))
                index >= after.size -> listOf(FieldChange(child, before[index].toString(), null))
                else -> diffJson(before[index], after[index], child)
            }
        }

    else -> listOf(FieldChange(path, before.toString(), after.toString()))
}
