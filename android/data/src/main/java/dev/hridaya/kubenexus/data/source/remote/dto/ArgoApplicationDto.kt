package dev.hridaya.kubenexus.data.source.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
internal data class ArgoApplicationDto(
    override val metadata: ObjectMetaDto = ObjectMetaDto(),
    val spec: ArgoApplicationSpecDto = ArgoApplicationSpecDto(),
    val status: ArgoApplicationStatusDto = ArgoApplicationStatusDto(),
    val operation: JsonObject? = null,
) : KubeObjectDto

@Serializable
internal data class ArgoApplicationSpecDto(
    val project: String? = null,
    val source: ArgoSourceDto? = null,
    // Argo CD ignores `source` when this is set.
    val sources: List<ArgoSourceDto> = emptyList(),
    val destination: ArgoDestinationDto = ArgoDestinationDto(),
    val syncPolicy: ArgoSyncPolicyDto = ArgoSyncPolicyDto(),
)

@Serializable
internal data class ArgoSyncPolicyDto(
    val syncOptions: List<String> = emptyList(),
    val retry: JsonObject? = null,
)

@Serializable
internal data class ArgoSourceDto(
    val repoURL: String = "",
    val path: String? = null,
    val chart: String? = null,
    val ref: String? = null,
    val targetRevision: String? = null,
)

@Serializable
internal data class ArgoDestinationDto(
    val server: String? = null,
    val name: String? = null,
    val namespace: String? = null,
)

@Serializable
internal data class ArgoApplicationStatusDto(
    val health: ArgoHealthDto = ArgoHealthDto(),
    val sync: ArgoSyncDto = ArgoSyncDto(),
    val operationState: ArgoOperationStateDto? = null,
)

@Serializable
internal data class ArgoHealthDto(
    val status: String? = null,
    val message: String? = null,
)

@Serializable
internal data class ArgoSyncDto(
    val status: String? = null,
)

@Serializable
internal data class ArgoOperationStateDto(
    val phase: String = "",
    val message: String? = null,
    val startedAt: String? = null,
    val finishedAt: String? = null,
)
