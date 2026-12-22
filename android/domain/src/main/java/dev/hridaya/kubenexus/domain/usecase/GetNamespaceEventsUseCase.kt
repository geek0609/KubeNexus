package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.K8sEventSummary
import dev.hridaya.kubenexus.domain.repository.ResourceRepository
import javax.inject.Inject

/** The newest events of everything in a namespace. */
class GetNamespaceEventsUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        namespace: String,
    ): Result<List<K8sEventSummary>> = resourceRepository.namespaceEvents(clusterId, namespace)
}
