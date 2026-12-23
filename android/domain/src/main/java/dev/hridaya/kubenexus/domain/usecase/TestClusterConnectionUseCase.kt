package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.repository.ClusterRepository
import javax.inject.Inject

class TestClusterConnectionUseCase @Inject constructor(private val repository: ClusterRepository) {
    suspend fun testCluster(clusterId: String): Result<String> =
        repository.testClusterById(clusterId)
}
