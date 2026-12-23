package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** A replica count with minus and plus around a field that can still be typed in. */
@Composable
internal fun ReplicaStepper(
    value: String,
    onValueChange: (String) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    imeAction: ImeAction = ImeAction.Done,
) {
    val count = value.trim().toIntOrNull()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        FilledTonalIconButton(
            onClick = { onValueChange(steppedReplicas(value, -1, range)) },
            enabled = count != null && count > range.first,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(AppIcons.Filled.Remove, contentDescription = "Decrease replicas")
        }
        AppTextField(
            value = value,
            onValueChange = onValueChange,
            isError = isError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = imeAction
            ),
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmallEmphasized.copy(textAlign = TextAlign.Center),
            modifier = Modifier
                .weight(1f, fill = false)
                .width(120.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f))
                .semantics { contentDescription = "Replicas" },
        )
        FilledTonalIconButton(
            onClick = { onValueChange(steppedReplicas(value, 1, range)) },
            enabled = count == null || count < range.last,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(AppIcons.Filled.Add, contentDescription = "Increase replicas")
        }
    }
}

/** [value] moved by [delta] within [range]; text that is no number starts at the lowest count. */
internal fun steppedReplicas(value: String, delta: Int, range: IntRange): String =
    (value.trim().toIntOrNull()?.plus(delta) ?: range.first).coerceIn(range).toString()
