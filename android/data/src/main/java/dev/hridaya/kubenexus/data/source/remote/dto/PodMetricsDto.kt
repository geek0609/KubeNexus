package dev.hridaya.kubenexus.data.source.remote.dto

import dev.hridaya.kubenexus.core.common.time.K8sTime
import dev.hridaya.kubenexus.core.common.util.QuantityParser
import dev.hridaya.kubenexus.domain.pods.PodMetricSample
import kotlinx.serialization.Serializable

@Serializable
internal data class ContainerUsageDto(
    val cpu: String = "",
    val memory: String = "",
)

@Serializable
internal data class MetricsContainerDto(
    val name: String = "",
    val usage: ContainerUsageDto = ContainerUsageDto(),
)

@Serializable
internal data class PodMetricsDto(
    val metadata: ObjectMetaDto = ObjectMetaDto(),
    val timestamp: String? = null,
    val window: String? = null,
    val containers: List<MetricsContainerDto> = emptyList(),
)

@Serializable
internal data class PodMetricsListDto(
    val items: List<PodMetricsDto> = emptyList(),
)

/**
 * Sums container usage into a single sample.
 *
 * Returns null when any container's usage cannot be parsed. A partial sum would
 * be plotted as a real, lower-than-actual figure, which is worse than showing no
 * point at all, so the whole sample is dropped instead.
 */
internal fun PodMetricsDto.toSample(): PodMetricSample? {
    if (metadata.name.isBlank()) return null
    if (containers.isEmpty()) return null

    var cpuCores = 0.0
    var memoryBytes = 0L
    containers.forEach { container ->
        val cpu = QuantityParser.parseCores(container.usage.cpu) ?: return null
        val memory = QuantityParser.parseBytes(container.usage.memory) ?: return null
        cpuCores += cpu
        memoryBytes += memory
    }

    return PodMetricSample(
        podName = metadata.name,
        timestampMillis = K8sTime.parseTimestampMillis(timestamp) ?: System.currentTimeMillis(),
        cpuCores = cpuCores,
        memoryBytes = memoryBytes,
    )
}
