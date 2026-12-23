package dev.hridaya.kubenexus.presentation.resources.list.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import dev.hridaya.kubenexus.presentation.common.share.ClipboardHelper
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow

/** One object's card, with a long-press menu of what its kind can do from the list. */
@Composable
fun ResourceListItem(
    row: ResourceRow,
    presentation: ResourcePresentation<*>,
    showNamespace: Boolean,
    shape: Shape,
    onOpen: () -> Unit,
    onOpenLogs: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier) {
        ResourceCard(
            row = row,
            showNamespace = showNamespace,
            onClick = onOpen,
            onLongClick = { menuOpen = true },
            shape = shape,
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("Copy name") },
                onClick = {
                    menuOpen = false
                    ClipboardHelper.copy(context, "Name", row.name, sensitive = false)
                },
            )
            if (presentation.hasLogs) {
                DropdownMenuItem(
                    text = { Text("Logs") },
                    onClick = {
                        menuOpen = false
                        onOpenLogs()
                    },
                )
            }
            if (presentation.deletable) {
                DropdownMenuItem(
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}
