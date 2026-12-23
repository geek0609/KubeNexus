package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Deletes one object from the cluster. */
class DeleteResourceUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<Unit> {
        if (name.isBlank()) {
            return Result.Error(AppError.Validation("${kind.type.kind} name is required"))
        }
        return resourceRepository.delete(clusterId, kind, namespace, name)
    }
}
