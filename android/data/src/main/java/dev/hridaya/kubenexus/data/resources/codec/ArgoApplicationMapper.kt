package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.core.common.time.K8sTime
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoApplicationDto
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoOperationStateDto
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoSourceDto
import dev.hridaya.kubenexus.domain.resources.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.resources.ArgoApplicationSummary
import dev.hridaya.kubenexus.domain.resources.ArgoDestination
import dev.hridaya.kubenexus.domain.resources.ArgoOperation
import dev.hridaya.kubenexus.domain.resources.ArgoSource
import dev.hridaya.kubenexus.domain.resources.ArgoSyncPolicy
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails

internal fun ArgoApplicationDto.toArgoApplicationSummary(): ArgoApplicationSummary {
    val namespace = metadata.namespaceOrDefault
    return ArgoApplicationSummary(
        id = "${namespace}_${metadata.name}",
        name = metadata.name,
        namespace = namespace,
        healthStatus = status.health.status?.ifBlank { null },
        syncStatus = status.sync.status?.ifBlank { null },
        creationTimestampMillis = K8sTime.parseTimestampMillis(metadata.creationTimestamp),
    )
}

/** Builds the describe view; [manifest] is the generic view of the same object. */
internal fun ArgoApplicationDto.toArgoApplicationDetails(
    manifest: GenericObjectDetails,
): ArgoApplicationDetails = ArgoApplicationDetails(
    manifest = manifest,
    healthStatus = status.health.status?.ifBlank { null },
    healthMessage = status.health.message?.ifBlank { null },
    syncStatus = status.sync.status?.ifBlank { null },
    project = spec.project?.ifBlank { null },
    sources = spec.sources.ifEmpty { listOfNotNull(spec.source) }.map { it.toDomain() },
    destination = ArgoDestination(
        server = spec.destination.server?.ifBlank { null },
        clusterName = spec.destination.name?.ifBlank { null },
        namespace = spec.destination.namespace?.ifBlank { null },
    ),
    lastOperation = status.operationState?.toDomain(),
    operationInProgress = operation != null,
    isDeleting = metadata.deletionTimestamp != null,
    resourceVersion = metadata.resourceVersion.orEmpty(),
    syncPolicy = ArgoSyncPolicy(
        syncOptions = spec.syncPolicy.syncOptions,
        retry = spec.syncPolicy.retry?.toString(),
    ),
)

private fun ArgoSourceDto.toDomain(): ArgoSource = ArgoSource(
    repoUrl = repoURL,
    path = path?.ifBlank { null },
    chart = chart?.ifBlank { null },
    ref = ref?.ifBlank { null },
    targetRevision = targetRevision?.ifBlank { null },
)

private fun ArgoOperationStateDto.toDomain(): ArgoOperation = ArgoOperation(
    phase = phase.ifBlank { "Unknown" },
    message = message?.ifBlank { null },
    startedAtMillis = K8sTime.parseTimestampMillis(startedAt),
    finishedAtMillis = K8sTime.parseTimestampMillis(finishedAt),
)
