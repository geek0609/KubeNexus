package dev.hridaya.kubenexus.presentation.pods.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.model.ClusterConnectionStatus
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.ChoiceToggleButton
import dev.hridaya.kubenexus.presentation.pods.components.GhosttyTerminalLogViewer
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiAction
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiState
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun LogsTabContent(
    uiState: PodDetailUiState,
    onAction: (PodDetailUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val containers =
        uiState.podDetails?.containers.orEmpty() + uiState.podDetails?.initContainers.orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        if (containers.size > 1) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                Text(
                    text = "Container:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(containers, key = { it.name }, contentType = { "container" }) { c ->
                        ChoiceToggleButton(
                            selected = c.name == uiState.selectedContainer,
                            onClick = { onAction(PodDetailUiAction.SelectContainer(c.name)) },
                            label = { Text(c.name) },
                        )
                    }
                }
            }
        }

        val isConnected =
            uiState.isOnline && uiState.clusterConnectionStatus == ClusterConnectionStatus.CONNECTED
        val isFetchEnabled = isConnected && !uiState.isLoadingLogs && !uiState.isStreamingLogs

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            var fetchMenuOpen by remember { mutableStateOf(false) }
            Box(modifier = Modifier.weight(1f)) {
                SplitButtonLayout(
                    leadingButton = {
                        SplitButtonDefaults.OutlinedLeadingButton(
                            onClick = { onAction(PodDetailUiAction.FetchLogs) },
                            enabled = isFetchEnabled,
                        ) {
                            if (uiState.isLoadingLogs) {
                                AppLoadingIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = LocalContentColor.current,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Fetching", maxLines = 1)
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isConnected) "Fetch Logs" else "Offline", maxLines = 1)
                            }
                        }
                    },
                    trailingButton = {
                        SplitButtonDefaults.OutlinedTrailingButton(
                            checked = fetchMenuOpen,
                            onCheckedChange = { fetchMenuOpen = it },
                            enabled = isFetchEnabled,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "More fetch options",
                                modifier = Modifier
                                    .size(SplitButtonDefaults.TrailingIconSize)
                                    .graphicsLayer { rotationZ = if (fetchMenuOpen) 180f else 0f },
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                DropdownMenuPopup(
                    expanded = fetchMenuOpen,
                    onDismissRequest = { fetchMenuOpen = false },
                ) {
                    DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                        DropdownMenuItem(
                            shape = MenuDefaults.itemShape(0, 1).shape,
                            text = { Text("Fetch all logs") },
                            leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                            onClick = {
                                fetchMenuOpen = false
                                onAction(PodDetailUiAction.FetchAllLogs)
                            },
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (uiState.isStreamingLogs) {
                        onAction(PodDetailUiAction.StopStreamingLogs)
                    } else {
                        onAction(PodDetailUiAction.StartStreamingLogs)
                    }
                },
                enabled = isConnected && !uiState.isLoadingLogs,
                colors = if (uiState.isStreamingLogs) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                shapes = ButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = if (uiState.isStreamingLogs) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (uiState.isStreamingLogs) "Stop Stream" else if (isConnected) "Stream Logs" else "Offline",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        Text(
            text = uiState.tailLines?.let { "Fetch gets the last $it lines. Use the arrow to fetch the full logs." }
                ?: "Use the arrow next to Fetch to get the full logs.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp, start = 2.dp),
        )

        GhosttyTerminalLogViewer(
            logs = uiState.logs,
            firstLineNumber = uiState.firstLogLineNumber,
            pasteDestination = uiState.logPasteDestination,
            onUploadLogs = { onAction(PodDetailUiAction.UploadLogs) },
            isStreaming = uiState.isStreamingLogs,
            onClearLogs = { onAction(PodDetailUiAction.ClearLogs) },
            title = uiState.podName,
            modifier = Modifier.weight(1f),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LogsTabContentPreview() {
    KubeNexusTheme {
        LogsTabContent(
            uiState = PodDetailUiState(
                podName = "nginx",
                namespace = "default",
                logs = listOf(
                    "2026-08-19 12:00:00 [info] Server started",
                    "2026-08-19 12:00:01 [info] Ready for connections",
                ),
                isOnline = true,
            ),
            onAction = {},
        )
    }
}
