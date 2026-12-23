package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class DeleteClusterUseCase @Inject constructor(private val repository: ClusterRepository) {
    suspend operator fun invoke(clusterId: String): Result<Unit> =
        repository.deleteCluster(clusterId)
}
