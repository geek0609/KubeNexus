package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.Cluster
import dev.hridaya.kubenexus.domain.repository.ClusterRepository
import javax.inject.Inject

class AddClusterUseCase @Inject constructor(private val repository: ClusterRepository) {
    suspend operator fun invoke(
        kubeconfigRaw: String,
        customName: String? = null,
        setAsActive: Boolean = true
    ): Result<Cluster> = repository.addCluster(
        kubeconfigRaw = kubeconfigRaw,
        customName = customName,
        setAsActive = setAsActive,
    )

    suspend fun connectionUrl(kubeconfigRaw: String): String? =
        repository.connectionUrl(kubeconfigRaw)
}
