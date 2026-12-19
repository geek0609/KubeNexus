package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.ClusterInfo
import dev.hridaya.kubenexus.domain.repository.ClusterRepository
import javax.inject.Inject

class GetClusterInfoUseCase @Inject constructor(private val repository: ClusterRepository) {
    suspend operator fun invoke(clusterId: String): Result<ClusterInfo> =
        repository.getClusterInfo(clusterId)
}
