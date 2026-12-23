package dev.hridaya.kubenexus.presentation.pods.components.terminal

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.hridaya.kubenexus.presentation.common.components.OverflowItem
import dev.hridaya.kubenexus.presentation.common.components.ToolbarOverflowMenu
import dev.hridaya.kubenexus.ui.icons.AppIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TerminalToolbar(
    isActive: Boolean,
    canAttach: Boolean,
    onAttach: () -> Unit,
    onDisconnect: () -> Unit,
    onShowKeyboard: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onSelectAll: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HorizontalFloatingToolbar(expanded = true, modifier = modifier) {
        FilledIconButton(
            onClick = if (isActive) onDisconnect else onAttach,
            enabled = isActive || canAttach,
            colors = if (isActive) {
                IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                )
            } else {
                IconButtonDefaults.filledIconButtonColors()
            },
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                imageVector = if (isActive) AppIcons.Outlined.Stop else AppIcons.Outlined.PlayArrow,
                contentDescription = if (isActive) "Disconnect" else "Attach",
            )
        }
        IconButton(
            onClick = onShowKeyboard,
            enabled = isActive,
            shapes = IconButtonDefaults.shapes()
        ) {
            Icon(AppIcons.Outlined.Keyboard, contentDescription = "Show keyboard")
        }
        IconButton(onClick = onCopy, shapes = IconButtonDefaults.shapes()) {
            Icon(AppIcons.Outlined.ContentCopy, contentDescription = "Copy")
        }
        IconButton(onClick = onPaste, enabled = isActive, shapes = IconButtonDefaults.shapes()) {
            Icon(AppIcons.Outlined.ContentPaste, contentDescription = "Paste")
        }
        ToolbarOverflowMenu(
            contentDescription = "More terminal options",
            items = listOf(
                OverflowItem("Select all", AppIcons.Outlined.SelectAll, onSelectAll),
                OverflowItem("Clear", AppIcons.Outlined.Clear, onClear),
            ),
        )
    }
}
