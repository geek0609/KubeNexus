package dev.hridaya.kubenexus.domain.namespaces

import javax.inject.Inject

class SetShowSystemNamespacesUseCase @Inject constructor(
    private val repository: NamespaceFilterRepository,
) {
    suspend operator fun invoke(clusterId: String?, show: Boolean) =
        repository.setShowSystem(clusterId, show)
}
