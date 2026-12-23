package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.APIResource
import dev.hridaya.kubenexus.domain.repository.ExploreRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class GetAPIResourcesUseCase @Inject constructor(
    private val exploreRepository: ExploreRepository,
) {
    fun getStream(clusterId: String?): Flow<List<APIResource>> {
        return exploreRepository.getAPIResourcesStream(clusterId)
    }

    fun getLastRefreshedStream(clusterId: String?): Flow<Long?> {
        return exploreRepository.getLastRefreshedStream(clusterId)
    }

    /** Fetches only when the cache is older than kubectl keeps its discovery cache. */
    suspend fun refreshIfStale(clusterId: String) {
        val refreshedAt = exploreRepository.getLastRefreshedStream(clusterId).first()
        if (refreshedAt == null || System.currentTimeMillis() - refreshedAt > MAX_CACHE_AGE_MS) {
            refresh(clusterId)
        }
    }

    suspend fun refresh(clusterId: String?): Result<List<APIResource>> {
        return exploreRepository.fetchAPIResources(clusterId)
    }

    private companion object {
        const val MAX_CACHE_AGE_MS = 6 * 60 * 60 * 1000L
    }
}
