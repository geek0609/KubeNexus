package dev.hridaya.kubenexus.presentation.home

import dev.hridaya.kubenexus.domain.model.ClusterInfo
import dev.hridaya.kubenexus.domain.model.NodeInfo
import dev.hridaya.kubenexus.presentation.pods.detail.components.formatBytes
import dev.hridaya.kubenexus.presentation.pods.detail.components.formatCores

/** How much of one resource a cluster's nodes use; [fraction] is 0 to 1. */
data class UsageStat(val label: String, val fraction: Float, val used: String, val total: String) {
    val percent: String get() = "${(fraction * 100).toInt()}%"
    val detail: String get() = "$used of $total"
}

/**
 * CPU, memory and pods across the cluster, summed over the nodes that report each. One that no
 * node reports is left out rather than shown as zero.
 */
fun ClusterInfo.usageStats(): List<UsageStat> = listOfNotNull(
    nodes.usage("CPU", { it.cpuUsageCores }, { it.cpuAllocatableCores }, ::formatCores),
    nodes.usage(
        "Memory",
        { it.memoryUsageBytes?.toDouble() },
        { it.memoryAllocatableBytes?.toDouble() },
    ) { formatBytes(it.toLong()) },
    nodes.usage(
        "Pods",
        { it.podCount?.toDouble() },
        { it.podCapacity?.toDouble() },
    ) { "${it.toInt()}" },
)

private fun List<NodeInfo>.usage(
    label: String,
    used: (NodeInfo) -> Double?,
    total: (NodeInfo) -> Double?,
    format: (Double) -> String,
): UsageStat? {
    val reporting = mapNotNull { node -> used(node)?.let { u -> total(node)?.let { t -> u to t } } }
    val usedSum = reporting.sumOf { it.first }
    val totalSum = reporting.sumOf { it.second }
    if (totalSum <= 0) return null
    return UsageStat(
        label = label,
        fraction = (usedSum / totalSum).toFloat().coerceIn(0f, 1f),
        used = format(usedSum),
        total = format(totalSum),
    )
}
