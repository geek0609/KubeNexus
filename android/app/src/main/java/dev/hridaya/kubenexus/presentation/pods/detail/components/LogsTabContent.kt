package dev.hridaya.kubenexus.presentation.pods.detail.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.presentation.logs.LogReader
import dev.hridaya.kubenexus.presentation.logs.components.LogViewer
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiAction
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiState

@Composable
internal fun LogsTabContent(
    uiState: PodDetailUiState,
    logs: LogReader,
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

        LogViewer(logs = logs, title = uiState.podName, modifier = Modifier.weight(1f))
    }
}
