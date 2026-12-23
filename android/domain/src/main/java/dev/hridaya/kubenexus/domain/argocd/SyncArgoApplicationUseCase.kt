package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceRepository
import javax.inject.Inject

/**
 * Asks Argo CD to sync an application to the revision its spec names, unless another operation
 * is still running. Argo CD updates its applications often, so a sync refused because the
 * application changed since it was read is tried again against the newer version.
 */
class SyncArgoApplicationUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        namespace: String,
        name: String,
    ): Result<Unit> {
        val kind = ResourceKinds.ArgoApplications
        var result: Result<Unit> = Result.Error(AppError.Unknown())
        repeat(MAX_ATTEMPTS) {
            val application =
                when (val read = resourceRepository.describe(clusterId, kind, namespace, name)) {
                    is Result.Success -> read.data
                    is Result.Error -> return read
                }
            if (application.isDeleting) {
                return Result.Error(AppError.Validation("\"$name\" is being deleted"))
            }
            if (application.operationInProgress) {
                return Result.Error(AppError.Validation("Another operation is already in progress"))
            }
            val patch = ArgoApplicationPatches.sync(application)
            result = resourceRepository.patch(clusterId, kind, namespace, name, patch)
            if ((result as? Result.Error)?.error !is AppError.Conflict) return result
        }
        return result
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
    }
}
