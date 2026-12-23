package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Reads one object as JSON text the user can edit. */
class GetEditableManifestUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<EditableManifest> =
        resourceRepository.editableManifest(clusterId, kind, namespace, name)
}
