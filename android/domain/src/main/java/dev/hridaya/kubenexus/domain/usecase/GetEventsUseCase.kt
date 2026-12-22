package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.K8sEventSummary
import dev.hridaya.kubenexus.domain.model.resource.ResourceType
import dev.hridaya.kubenexus.domain.repository.ResourceRepository
import javax.inject.Inject

/** The events about one object, newest first. */
class GetEventsUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<List<K8sEventSummary>> = resourceRepository.events(clusterId, type, namespace, name)
}
