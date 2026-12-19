package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.resource.EditableManifest
import dev.hridaya.kubenexus.domain.model.resource.ResourceKind
import dev.hridaya.kubenexus.domain.repository.ResourceRepository
import javax.inject.Inject

/** Saves an edited manifest, sending only what differs from [original]. */
class UpdateManifestUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        original: EditableManifest,
        editedText: String,
    ): Result<Unit> = resourceRepository.patchManifest(
        clusterId, kind, namespace, name, original, editedText,
    )
}
