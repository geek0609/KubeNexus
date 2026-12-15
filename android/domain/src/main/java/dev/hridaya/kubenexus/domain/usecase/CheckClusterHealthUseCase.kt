package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.ClusterHealth
import dev.hridaya.kubenexus.domain.repository.ClusterRepository
import javax.inject.Inject

class CheckClusterHealthUseCase @Inject constructor(private val repository: ClusterRepository) {
    suspend fun checkHealth(clusterId: String): Result<ClusterHealth> =
        repository.checkClusterHealth(clusterId)
}
