package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result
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
