package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Asks a saved cluster whether it is healthy. Screens use [ActiveCluster.recheck]. */
class CheckClusterHealthUseCase @Inject constructor(private val repository: ClusterRepository) {
    suspend operator fun invoke(clusterId: String): Result<ClusterHealth> =
        repository.checkClusterHealth(clusterId)
}
