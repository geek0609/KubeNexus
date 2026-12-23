package dev.hridaya.kubenexus.presentation.pods.components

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.ui.icons.AppIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LogToolbar(
    isStreaming: Boolean,
    isFetching: Boolean,
    isConnected: Boolean,
    showSearch: Boolean,
    wrapLines: Boolean,
    onToggleStream: () -> Unit,
    onFetch: () -> Unit,
    onFetchAll: () -> Unit,
    onToggleSearch: () -> Unit,
    onToggleWrap: () -> Unit,
    onCopyAll: () -> Unit,
    onExportFile: () -> Unit,
    onExportPastebin: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canFetch = isConnected && !isFetching && !isStreaming

    HorizontalFloatingToolbar(expanded = true, modifier = modifier) {
        FilledIconButton(
            onClick = onToggleStream,
            enabled = isConnected && !isFetching,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                imageVector = if (isStreaming) AppIcons.Outlined.Stop else AppIcons.Outlined.PlayArrow,
                contentDescription = if (isStreaming) "Stop stream" else "Stream logs",
            )
        }
        IconButton(onClick = onFetch, enabled = canFetch, shapes = IconButtonDefaults.shapes()) {
            if (isFetching) {
                AppLoadingIndicator(
                    modifier = Modifier.size(24.dp),
                    color = LocalContentColor.current
                )
            } else {
                Icon(AppIcons.Outlined.Description, contentDescription = "Fetch logs")
            }
        }
        IconToggleButton(
            checked = showSearch,
            onCheckedChange = { onToggleSearch() },
            shapes = IconButtonDefaults.toggleableShapes(),
        ) {
            Icon(AppIcons.Outlined.Search, contentDescription = "Search")
        }
        IconToggleButton(
            checked = wrapLines,
            onCheckedChange = { onToggleWrap() },
            shapes = IconButtonDefaults.toggleableShapes(),
        ) {
            Icon(AppIcons.AutoMirrored.Outlined.WrapText, contentDescription = "Wrap lines")
        }
        ToolbarOverflowMenu(
            contentDescription = "More log options",
            items = listOf(
                OverflowItem("Fetch all logs", AppIcons.Outlined.Description, onFetchAll, canFetch),
                OverflowItem("Copy all", AppIcons.Outlined.ContentCopy, onCopyAll),
                OverflowItem("Export as file", AppIcons.Outlined.FileDownload, onExportFile),
                OverflowItem("Share as link", AppIcons.Outlined.CloudUpload, onExportPastebin),
                OverflowItem("Clear", AppIcons.Outlined.Clear, onClearLogs),
            ),
        )
    }
}
