package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.presentation.common.JsonPath
import dev.hridaya.kubenexus.presentation.common.modify
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * A JSON object as an accordion of boxed sections: every object or list opens to its own box,
 * and every other value is a key/value row. With [onChange] set each value can be edited and
 * each field removed or added, and the whole new document is handed back; without it the tree
 * is read-only.
 */
@Composable
fun JsonTree(
    root: JsonObject,
    modifier: Modifier = Modifier,
    onChange: ((JsonObject) -> Unit)? = null,
) {
    // One edit function for the life of the tree, so a keystroke does not hand every node a new
    // lambda and force the whole tree to recompose; only the nodes on the changed path do.
    val latestRoot by rememberUpdatedState(root)
    val latestOnChange by rememberUpdatedState(onChange)
    val edit: JsonEdit? = if (onChange == null) {
        null
    } else {
        remember<JsonEdit> {
            { path, change -> (latestRoot.modify(path, change) as? JsonObject)?.let { latestOnChange?.invoke(it) } }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        Children(value = root, path = NodePath(emptyList()), edit = edit)
    }
}

/** A node's place in the tree, compared by value so an unchanged node can be skipped on recomposition. */
@Immutable
private data class NodePath(val steps: JsonPath) {
    operator fun plus(step: String) = NodePath(steps + step)
}

private typealias JsonEdit = (path: JsonPath, change: (JsonElement) -> JsonElement?) -> Unit

@Composable
private fun Children(value: JsonElement, path: NodePath, edit: JsonEdit?) {
    val entries = when (value) {
        is JsonObject -> value.entries.map { it.key to it.value }
        is JsonArray -> value.mapIndexed { index, item -> index.toString() to item }
        else -> emptyList()
    }
    entries.forEach { (key, child) ->
        key(key) {
            val label = if (value is JsonArray) "[$key]" else key
            JsonNode(
                label = label,
                value = child,
                path = path + key,
                edit = edit,
                onRemove = edit?.let { { it((path + key).steps) { null } } },
            )
        }
    }
    if (edit != null) AddEntry(container = value, onAdd = { key, added ->
        edit(path.steps) { container ->
            when (container) {
                is JsonObject -> JsonObject(container + (key to added))
                is JsonArray -> JsonArray(container + added)
                else -> container
            }
        }
    })
}

@Composable
private fun JsonNode(
    label: String,
    value: JsonElement,
    path: NodePath,
    edit: JsonEdit?,
    onRemove: (() -> Unit)?,
) {
    when (value) {
        is JsonObject, is JsonArray -> Section(label, value, path, edit, onRemove)
        is JsonPrimitive -> if (edit == null) {
            MetadataKeyValueRow(key = label, value = if (value is JsonNull) "null" else value.content)
        } else {
            PrimitiveEditor(label, value, onValue = { new -> edit(path.steps) { new } }, onRemove = onRemove)
        }
    }
}

@Composable
private fun Section(
    label: String,
    value: JsonElement,
    path: NodePath,
    edit: JsonEdit?,
    onRemove: (() -> Unit)?,
) {
    var expanded by rememberSaveable(path.steps.joinToString("/")) { mutableStateOf(path.steps.size <= 1) }
    val rotation = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "jsonSectionChevron",
    )
    val count = if (value is JsonObject) value.size else (value as JsonArray).size
    val brackets = if (value is JsonObject) "{$count}" else "[$count]"

    val title = buildAnnotatedString {
        append(label)
        withStyle(
            SpanStyle(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Normal,
                fontSize = MaterialTheme.typography.labelSmall.fontSize,
            ),
        ) { append("  $brackets") }
    }
    val body: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (count == 0 && edit == null) {
                Text(
                    text = "Empty",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Children(value = value, path = path, edit = edit)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 32.dp)
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button) { expanded = !expanded },
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse $label" else "Expand $label",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .offset(x = (-3).dp, y = 6.dp)
                    .size(20.dp)
                    .graphicsLayer { rotationZ = rotation.value },
            )
            Spacer(Modifier.width(1.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp),
            )
            if (onRemove != null) RemoveButton(label, onRemove)
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                    fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                    fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            if (path.steps.size == 1) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) { body() }
                }
            } else {
                // Drawn behind the content instead of measured: an intrinsic-height row would
                // measure its children twice per level, which is exponential in the depth.
                val guide = MaterialTheme.colorScheme.outlineVariant
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 9.dp, top = 4.dp)
                        .drawBehind {
                            drawRoundRect(
                                color = guide,
                                size = Size(2.dp.toPx(), size.height),
                                cornerRadius = CornerRadius(1.dp.toPx()),
                            )
                        }
                        .padding(start = 10.dp),
                ) { body() }
            }
        }
    }
}

@Composable
private fun RemoveButton(label: String, onRemove: () -> Unit) {
    IconButton(onClick = onRemove, modifier = Modifier.size(32.dp), shapes = IconButtonDefaults.shapes()) {
        Icon(
            imageVector = Icons.Outlined.DeleteOutline,
            contentDescription = "Remove $label",
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PrimitiveEditor(
    label: String,
    value: JsonPrimitive,
    onValue: (JsonElement) -> Unit,
    onRemove: (() -> Unit)?,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            when {
                value is JsonNull -> FieldBox(label) {
                    Text(
                        text = "null",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                value.isString -> AppTextField(
                    value = value.content,
                    onValueChange = { onValue(JsonPrimitive(it)) },
                    label = { Text(label) },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth(),
                )

                value.booleanOrNull != null -> FieldBox(label) {
                    Switch(checked = value.booleanOrNull == true, onCheckedChange = { onValue(JsonPrimitive(it)) })
                }

                else -> NumberField(label, value.content, onValue)
            }
        }
        if (onRemove != null) RemoveButton(label, onRemove)
    }
}

/** A row drawn like the outlined text fields around it: same outline, shape and height. */
@Composable
private fun FieldBox(label: String, trailing: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = OutlinedTextFieldDefaults.MinHeight)
            .background(
                OutlinedTextFieldDefaults.tonalColors().unfocusedContainerColor,
                OutlinedTextFieldDefaults.roundedShape,
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                OutlinedTextFieldDefaults.roundedShape,
            )
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

/** Keeps what is typed, and hands on a number only once the text is one. */
@Composable
private fun NumberField(label: String, initial: String, onValue: (JsonElement) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AppTextField(
        value = text,
        onValueChange = { typed ->
            text = typed
            parseNumber(typed)?.let(onValue)
        },
        label = { Text(label) },
        isError = parseNumber(text) == null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun parseNumber(text: String): JsonPrimitive? =
    text.toLongOrNull()?.let(::JsonPrimitive)
        ?: text.toDoubleOrNull()?.takeIf { it.isFinite() }?.let(::JsonPrimitive)

private enum class NewValueType(val label: String, val default: () -> JsonElement) {
    Text("Text", { JsonPrimitive("") }),
    Number("Number", { JsonPrimitive(0) }),
    Switch("Yes/no", { JsonPrimitive(false) }),
    Object("Object", { JsonObject(emptyMap()) }),
    List("List", { JsonArray(emptyList()) }),
}

@Composable
private fun AddEntry(container: JsonElement, onAdd: (key: String, value: JsonElement) -> Unit) {
    if (container !is JsonObject && container !is JsonArray) return
    var showing by remember { mutableStateOf(false) }
    TextButton(
        onClick = { showing = true },
        contentPadding = PaddingValues(end = 16.dp),
    ) {
        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (container is JsonObject) "Add field" else "Add item")
    }
    if (showing) {
        AddEntryDialog(
            existingKeys = (container as? JsonObject)?.keys,
            onDismiss = { showing = false },
            onAdd = { key, value ->
                showing = false
                onAdd(key, value)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEntryDialog(
    existingKeys: Set<String>?,
    onDismiss: () -> Unit,
    onAdd: (key: String, value: JsonElement) -> Unit,
) {
    var key by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(NewValueType.Text) }
    val needsKey = existingKeys != null
    val keyError = when {
        !needsKey -> null
        key.isBlank() -> "Required"
        key in existingKeys.orEmpty() -> "Already there"
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (needsKey) "Add field" else "Add item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (needsKey) {
                    AppTextField(
                        value = key,
                        onValueChange = { key = it },
                        label = { Text("Name") },
                        isError = key.isNotEmpty() && keyError != null,
                        supportingText = if (key.isNotEmpty()) keyError?.let { { Text(it) } } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NewValueType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(option.label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(key, type.default()) }, enabled = keyError == null) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
