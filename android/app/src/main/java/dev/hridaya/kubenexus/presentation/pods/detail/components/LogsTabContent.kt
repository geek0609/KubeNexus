package dev.hridaya.kubenexus.presentation.pods.detail.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.model.ClusterConnectionStatus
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
            ContainerPicker(
                containers = containers,
                selected = uiState.selectedContainer,
                onSelect = { onAction(PodDetailUiAction.SelectContainer(it)) },
            )
        }

        val isConnected =
            uiState.isOnline && uiState.clusterConnectionStatus == ClusterConnectionStatus.CONNECTED

        GhosttyTerminalLogViewer(
            logs = uiState.logs,
            firstLineNumber = uiState.firstLogLineNumber,
            pasteProvider = uiState.logPasteProvider,
            onUploadLogs = { provider, text ->
                onAction(
                    PodDetailUiAction.UploadLogs(
                        provider,
                        text
                    )
                )
            },
            isStreaming = uiState.isStreamingLogs,
            onClearLogs = { onAction(PodDetailUiAction.ClearLogs) },
            title = uiState.podName,
            isFetching = uiState.isLoadingLogs,
            isConnected = isConnected,
            onFetch = { onAction(PodDetailUiAction.FetchLogs) },
            onFetchAll = { onAction(PodDetailUiAction.FetchAllLogs) },
            onToggleStream = {
                onAction(
                    if (uiState.isStreamingLogs) {
                        PodDetailUiAction.StopStreamingLogs
                    } else {
                        PodDetailUiAction.StartStreamingLogs
                    },
                )
            },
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
