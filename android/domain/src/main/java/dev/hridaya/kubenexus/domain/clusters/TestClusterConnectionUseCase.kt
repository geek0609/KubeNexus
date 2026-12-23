package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Tries to connect to a saved cluster. Screens use [ActiveCluster.test]. */
class TestClusterConnectionUseCase @Inject constructor(private val repository: ClusterRepository) {
    suspend operator fun invoke(clusterId: String): Result<String> =
        repository.testClusterById(clusterId)
}
