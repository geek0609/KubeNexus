package dev.hridaya.kubenexus.domain.namespaces

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Creates an empty namespace. */
class CreateNamespaceUseCase @Inject constructor(
    private val namespaceRepository: NamespaceRepository,
) {
    suspend operator fun invoke(clusterId: String?, name: String): Result<Unit> =
        namespaceRepository.create(clusterId, name)
}
