package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceRepository
import javax.inject.Inject

/** Asks Argo CD to compare an application with its source again, without syncing it. */
class RefreshArgoApplicationUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        namespace: String,
        name: String,
    ): Result<Unit> = resourceRepository.patch(
        clusterId,
        ResourceKinds.ArgoApplications,
        namespace,
        name,
        ArgoApplicationPatches.REFRESH,
    )
}
