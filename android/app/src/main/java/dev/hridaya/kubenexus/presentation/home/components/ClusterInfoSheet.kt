package dev.hridaya.kubenexus.presentation.home.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.model.Cluster
import dev.hridaya.kubenexus.domain.model.ClusterInfo
import dev.hridaya.kubenexus.domain.model.NodeInfo
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.Tag
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.home.ClusterInfoUiState
import dev.hridaya.kubenexus.presentation.pods.detail.components.formatBytes
import dev.hridaya.kubenexus.presentation.pods.detail.components.formatCores
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.statusColors

/** Nodes of one cluster with their live CPU, memory and pod usage, like `kubectl top nodes`. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ClusterInfoSheet(
    state: ClusterInfoUiState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        modifier = modifier,
    ) {
        ClusterInfoContent(state)
    }
}

@Composable
internal fun ClusterInfoContent(state: ClusterInfoUiState, modifier: Modifier = Modifier) {
    Column(
        // The sheet grows to fit what loaded instead of jumping to its new height.
        modifier = modifier
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = state.cluster.name,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val info = state.info
        when {
            state.isLoading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) { AppLoadingIndicator() }

            info == null -> Text(
                text = state.error ?: "Could not load cluster information.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 24.dp),
            )

            info.nodes.isEmpty() -> Text(
                text = "This cluster reports no nodes.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 24.dp),
            )

            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 16.dp),
            ) {
                item(key = "summary") {
                    Box(itemMotion()) {
                        ClusterSummary(info)
                    }
                }
                if (!info.metricsAvailable) {
                    item(key = "no-metrics") {
                        Box(itemMotion()) {
                            Text(
                                text = "Usage is unavailable: the cluster has no metrics server, " +
                                    "or it cannot be read.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                items(info.nodes, key = { it.name }) {
                    Box(itemMotion()) {
                        NodeCard(it)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClusterSummary(info: ClusterInfo) {
    val nodes = info.nodes
    val ready = nodes.count { it.ready }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "${nodes.size} ${if (nodes.size == 1) "node" else "nodes"} · $ready ready",
                style = MaterialTheme.typography.titleMedium,
            )
            if (info.metricsAvailable) {
                UsageBar(
                    label = "CPU",
                    fraction = nodes.fraction(
                        { it.cpuUsageCores },
                        { it.cpuAllocatableCores },
                    ),
                    detail = nodes.sumOf { it.cpuUsageCores ?: 0.0 }.let(::formatCores) +
                        " of " + nodes.sumOf { it.cpuAllocatableCores ?: 0.0 }.let(::formatCores),
                )
                UsageBar(
                    label = "Memory",
                    fraction = nodes.fraction(
                        { it.memoryUsageBytes?.toDouble() },
                        { it.memoryAllocatableBytes?.toDouble() },
                    ),
                    detail = nodes.sumOf { it.memoryUsageBytes ?: 0L }.let(::formatBytes) +
                        " of " + nodes.sumOf { it.memoryAllocatableBytes ?: 0L }.let(::formatBytes),
                )
            }
            if (nodes.all { it.podCount != null }) {
                UsageBar(
                    label = "Pods",
                    fraction = nodes.fraction(
                        { it.podCount?.toDouble() },
                        { it.podCapacity?.toDouble() },
                    ),
                    detail = "${nodes.sumOf { it.podCount ?: 0 }} of " +
                        "${nodes.sumOf { it.podCapacity ?: 0 }}",
                )
            }
        }
    }
}

/** Used over allocatable across the nodes that report both; 0 when none does. */
private fun List<NodeInfo>.fraction(
    used: (NodeInfo) -> Double?,
    total: (NodeInfo) -> Double?,
): Float {
    val reporting = filter { used(it) != null && total(it) != null }
    val capacity = reporting.sumOf { total(it)!! }
    return if (capacity > 0) (reporting.sumOf { used(it)!! } / capacity).toFloat() else 0f
}

@Composable
private fun NodeCard(node: NodeInfo) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = node.name,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (node.ready) {
                    Tag("Ready", statusColors.successContainer, statusColors.onSuccessContainer)
                } else {
                    Tag(
                        "Not ready",
                        MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                if (!node.schedulable) {
                    Tag("Cordoned", statusColors.warningContainer, statusColors.onWarningContainer)
                }
                node.pressures.forEach {
                    Tag(it, statusColors.warningContainer, statusColors.onWarningContainer)
                }
                node.roles.forEach {
                    Tag(
                        it,
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val cpuUsed = node.cpuUsageCores
            val cpuTotal = node.cpuAllocatableCores
            if (cpuUsed != null && cpuTotal != null && cpuTotal > 0) {
                UsageBar(
                    "CPU",
                    (cpuUsed / cpuTotal).toFloat(),
                    "${formatCores(cpuUsed)} of ${formatCores(cpuTotal)}",
                )
            }
            val memUsed = node.memoryUsageBytes
            val memTotal = node.memoryAllocatableBytes
            if (memUsed != null && memTotal != null && memTotal > 0) {
                UsageBar(
                    "Memory",
                    (memUsed.toDouble() / memTotal).toFloat(),
                    "${formatBytes(memUsed)} of ${formatBytes(memTotal)}",
                )
            }
            val pods = node.podCount
            val capacity = node.podCapacity
            if (pods != null && capacity != null && capacity > 0) {
                UsageBar("Pods", pods.toFloat() / capacity, "$pods of $capacity")
            }
            Text(
                text = listOf(
                    node.kubeletVersion,
                    node.osImage,
                    node.containerRuntime,
                    node.architecture,
                    node.internalIp,
                ).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UsageBar(label: String, fraction: Float, detail: String) {
    val clamped = fraction.coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(
                text = "$detail · ${(clamped * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(progress = { clamped }, modifier = Modifier.fillMaxWidth())
    }
}

@Preview(showBackground = true)
@Composable
private fun ClusterInfoContentPreview() {
    KubeNexusTheme {
        ClusterInfoContent(
            ClusterInfoUiState(
                cluster = Cluster(
                    id = "1",
                    name = "production",
                    serverUrl = "https://k8s.example.com:6443",
                    contextName = "prod",
                    userName = "admin",
                    namespace = "default",
                ),
                isLoading = false,
                info = ClusterInfo(
                    nodes = listOf(
                        NodeInfo(
                            name = "cp-1",
                            roles = listOf("control-plane"),
                            ready = true,
                            schedulable = true,
                            pressures = emptyList(),
                            kubeletVersion = "v1.30.0",
                            osImage = "Ubuntu 24.04",
                            containerRuntime = "containerd://1.7.2",
                            architecture = "arm64",
                            internalIp = "10.0.0.1",
                            cpuUsageCores = 0.98,
                            cpuAllocatableCores = 3.92,
                            memoryUsageBytes = 3L shl 30,
                            memoryAllocatableBytes = 7L shl 30,
                            podCount = 12,
                            podCapacity = 110,
                        ),
                    ),
                    metricsAvailable = true,
                ),
            ),
        )
    }
}
