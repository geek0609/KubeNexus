package dev.hridaya.kubenexus.presentation.logs.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.OverflowItem
import dev.hridaya.kubenexus.presentation.common.components.ToolbarOverflowMenu
import dev.hridaya.kubenexus.presentation.logs.LogsUiAction
import dev.hridaya.kubenexus.presentation.logs.LogsUiState
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** How the lines are shown, which the toolbar switches. */
@Stable
internal class LogDisplay {
    var showSearch by mutableStateOf(false)
    var wrapLines by mutableStateOf(true)
}

internal enum class LogExport { COPY, FILE, LINK }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LogToolbar(
    state: LogsUiState,
    display: LogDisplay,
    onAction: (LogsUiAction) -> Unit,
    onExport: (LogExport) -> Unit,
    modifier: Modifier = Modifier,
) {
    val canFetch = state.isConnected && !state.isLoading && !state.isStreaming

    HorizontalFloatingToolbar(expanded = true, modifier = modifier) {
        FilledIconButton(
            onClick = { onAction(LogsUiAction.ToggleStream) },
            enabled = state.isConnected && !state.isLoading,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                imageVector = if (state.isStreaming) AppIcons.Outlined.Stop else AppIcons.Outlined.PlayArrow,
                contentDescription = if (state.isStreaming) "Stop stream" else "Stream logs",
            )
        }
        IconButton(
            onClick = { onAction(LogsUiAction.Fetch()) },
            enabled = canFetch,
            shapes = IconButtonDefaults.shapes(),
        ) {
            if (state.isLoading) {
                AppLoadingIndicator(
                    modifier = Modifier.size(24.dp),
                    color = LocalContentColor.current
                )
            } else {
                Icon(AppIcons.Outlined.Description, contentDescription = "Fetch logs")
            }
        }
        IconToggleButton(
            checked = display.showSearch,
            onCheckedChange = { display.showSearch = it },
            shapes = IconButtonDefaults.toggleableShapes(),
        ) {
            Icon(AppIcons.Outlined.Search, contentDescription = "Search")
        }
        IconToggleButton(
            checked = display.wrapLines,
            onCheckedChange = { display.wrapLines = it },
            shapes = IconButtonDefaults.toggleableShapes(),
        ) {
            Icon(AppIcons.AutoMirrored.Outlined.WrapText, contentDescription = "Wrap lines")
        }
        ToolbarOverflowMenu(
            contentDescription = "More log options",
            items = listOf(
                OverflowItem(
                    label = "Fetch all logs",
                    icon = AppIcons.Outlined.Description,
                    onClick = { onAction(LogsUiAction.Fetch(all = true)) },
                    enabled = canFetch,
                ),
                OverflowItem("Copy all", AppIcons.Outlined.ContentCopy, { onExport(LogExport.COPY) }),
                OverflowItem("Export as file", AppIcons.Outlined.FileDownload, { onExport(LogExport.FILE) }),
                OverflowItem("Share as link", AppIcons.Outlined.CloudUpload, { onExport(LogExport.LINK) }),
                OverflowItem("Clear", AppIcons.Outlined.Clear, { onAction(LogsUiAction.Clear) }),
            ),
        )
    }
}
