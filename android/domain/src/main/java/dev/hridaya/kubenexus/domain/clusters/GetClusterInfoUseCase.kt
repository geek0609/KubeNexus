package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class GetClusterInfoUseCase @Inject constructor(private val repository: ClusterRepository) {
    suspend operator fun invoke(clusterId: String): Result<ClusterInfo> =
        repository.getClusterInfo(clusterId)
}
