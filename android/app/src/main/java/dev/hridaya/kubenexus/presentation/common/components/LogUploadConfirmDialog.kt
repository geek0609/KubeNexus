package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import dev.hridaya.kubenexus.domain.model.LogPasteProvider

/** Asks before logs leave the device for a paste service, where the link alone gives access. */
@Composable
fun LogUploadConfirmDialog(
    provider: LogPasteProvider,
    text: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lineCount = remember(text) { text.trimEnd().lines().size }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Upload logs?") },
        text = {
            Text(
                "${if (lineCount == 1) "1 line goes" else "$lineCount lines go"} to " +
                        "${provider.host}. Anyone with the link can read them, so check " +
                        "for secrets first.",
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, shapes = ButtonDefaults.shapes()) { Text("Upload") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
        },
        modifier = modifier,
    )
}
