package dev.hridaya.kubenexus.presentation.pods.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.model.ClusterConnectionStatus
import dev.hridaya.kubenexus.domain.model.ContainerDetail
import dev.hridaya.kubenexus.domain.model.PodConditionDetail
import dev.hridaya.kubenexus.domain.model.PodDetails
import dev.hridaya.kubenexus.domain.model.PodStatus
import dev.hridaya.kubenexus.presentation.common.components.DeleteResourceButton
import dev.hridaya.kubenexus.presentation.common.components.LoadingContent
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiAction
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiState
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun DescribeTabContent(
    uiState: PodDetailUiState,
    onAction: (PodDetailUiAction) -> Unit,
    onNavigateToLogs: (String) -> Unit,
    onNavigateToTerminal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val details = uiState.podDetails
    when {
        details != null -> LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = modifier.fillMaxSize(),
        ) {
            item(key = "static/0") {
                Box(itemMotion()) {
                    PodStatusCard(details = details)
                }
            }

            if (details.initContainers.isNotEmpty()) {
                item(key = "static/1") {
                    Box(itemMotion()) {
                        SectionTitle(text = "Init Containers (${details.initContainers.size})")
                    }
                }

                val isConnected =
                    uiState.isOnline && uiState.clusterConnectionStatus == ClusterConnectionStatus.CONNECTED

                items(
                    details.initContainers,
                    key = { "init/${it.name}" },
                    contentType = { "container" },
                ) { container ->
                    Box(itemMotion()) {
                        ContainerCard(
                            container = container,
                            isInitContainer = true,
                            isOnline = isConnected,
                            onViewLogsClick = { onNavigateToLogs(container.name) },
                            onOpenTerminalClick = { onNavigateToTerminal(container.name) },
                        )
                    }
                }
            }

            item(key = "static/2") {
                Box(itemMotion()) {
                    SectionTitle(text = "Containers (${details.containers.size})")
                }
            }

            val isConnected =
                uiState.isOnline && uiState.clusterConnectionStatus == ClusterConnectionStatus.CONNECTED

            items(
                details.containers,
                key = { "container/${it.name}" },
                contentType = { "container" },
            ) { container ->
                Box(itemMotion()) {
                    ContainerCard(
                        container = container,
                        isInitContainer = false,
                        isOnline = isConnected,
                        onViewLogsClick = { onNavigateToLogs(container.name) },
                        onOpenTerminalClick = { onNavigateToTerminal(container.name) },
                    )
                }
            }

            if (details.conditions.isNotEmpty()) {
                item(key = "static/3") {
                    Box(itemMotion()) {
                        SectionTitle(text = "Conditions")
                    }
                }

                item(key = "static/4") {
                    Box(itemMotion()) {
                        ConditionsCard(conditions = details.conditions)
                    }
                }
            }

            if (uiState.isOnline && uiState.clusterConnectionStatus == ClusterConnectionStatus.CONNECTED) {
                item(key = "static/5") {
                    Box(itemMotion()) {
                        PodMetricsSection(
                            samples = uiState.metricsSamples,
                            selectedRange = uiState.metricsRange,
                            isLoading = uiState.isLoadingMetrics,
                            onSelectRange = { onAction(PodDetailUiAction.SelectMetricsRange(it)) },
                        )
                    }
                }
            }

            if (details.events.isNotEmpty()) {
                item(key = "static/6") {
                    Box(itemMotion()) {
                        SectionTitle(text = "Events")
                    }
                }

                items(details.events, contentType = { "event" }) { event ->
                    Box(itemMotion()) {
                        EventCard(event = event)
                    }
                }
            }

            if (details.volumes.isNotEmpty()) {
                item(key = "static/7") {
                    Box(itemMotion()) {
                        SectionTitle(text = "Volumes (${details.volumes.size})")
                    }
                }

                item(key = "static/8") {
                    Box(itemMotion()) {
                        VolumesCard(volumes = details.volumes)
                    }
                }
            }

            if (details.labels.isNotEmpty()) {
                item(key = "static/9") {
                    Box(itemMotion()) {
                        SectionTitle(text = "Labels")
                    }
                }

                item(key = "static/10") {
                    Box(itemMotion()) {
                        LabelsCard(labels = details.labels)
                    }
                }
            }

            if (details.annotations.isNotEmpty()) {
                item(key = "static/11") {
                    Box(itemMotion()) {
                        SectionTitle(text = "Annotations")
                    }
                }

                item(key = "static/12") {
                    Box(itemMotion()) {
                        LabelsCard(labels = details.annotations)
                    }
                }
            }

            item(key = "static/13") {
                Box(itemMotion()) {
                    DeleteResourceButton(
                        text = "Delete Pod",
                        onClick = { onAction(PodDetailUiAction.ShowDeleteDialog(true)) },
                        modifier = Modifier.padding(top = 16.dp, bottom = 24.dp),
                    )
                }
            }
        }

        uiState.isLoading -> Box(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center,
        ) {
            LoadingContent(message = "Executing describe pod")
        }

        else -> DescribeErrorContent(
            errorMessage = uiState.errorMessage,
            onRetry = { onAction(PodDetailUiAction.RefreshDescribe) },
            modifier = modifier,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DescribeTabContentPreview() {
    KubeNexusTheme {
        DescribeTabContent(
            uiState = PodDetailUiState(
                podName = "nginx",
                namespace = "default",
                podDetails = PodDetails(
                    name = "nginx",
                    namespace = "default",
                    status = PodStatus.RUNNING,
                    node = "worker-1",
                    ip = "10.244.1.4",
                    hostIp = "192.168.1.10",
                    startTime = "2026-08-19T10:00:00Z",
                    labels = mapOf("app" to "nginx"),
                    annotations = emptyMap(),
                    containers = listOf(
                        ContainerDetail(
                            name = "nginx",
                            image = "nginx:alpine",
                            ready = true,
                            restartCount = 0,
                            state = "Running",
                        )
                    ),
                    conditions = listOf(
                        PodConditionDetail(type = "Ready", status = "True")
                    ),
                    events = emptyList(),
                ),
            ),
            onAction = {},
            onNavigateToLogs = {},
            onNavigateToTerminal = {},
        )
    }
}
