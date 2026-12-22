package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.Pod
import dev.hridaya.kubenexus.domain.model.resource.ResourceType
import dev.hridaya.kubenexus.domain.repository.ResourceRepository
import javax.inject.Inject

/** The pods an object runs. */
class GetRelatedPodsUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<List<Pod>> = resourceRepository.relatedPods(clusterId, type, namespace, name)
}
