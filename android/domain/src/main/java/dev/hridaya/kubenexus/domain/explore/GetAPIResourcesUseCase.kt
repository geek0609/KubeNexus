package dev.hridaya.kubenexus.domain.explore

import dev.hridaya.kubenexus.core.common.result.Result
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetAPIResourcesUseCase @Inject constructor(
    private val exploreRepository: ExploreRepository,
) {
    fun getStream(clusterId: String?): Flow<List<APIResource>> =
        exploreRepository.getAPIResourcesStream(clusterId)

    fun getLastRefreshedStream(clusterId: String?): Flow<Long?> =
        exploreRepository.getLastRefreshedStream(clusterId)

    suspend fun refresh(clusterId: String?): Result<List<APIResource>> =
        exploreRepository.fetchAPIResources(clusterId)
}
