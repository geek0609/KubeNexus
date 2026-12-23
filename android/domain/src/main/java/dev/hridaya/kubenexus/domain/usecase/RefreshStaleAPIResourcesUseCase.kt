package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.domain.repository.ExploreRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Asks the cluster for its API resources once the cached list is older than kubectl keeps its own. */
class RefreshStaleAPIResourcesUseCase @Inject constructor(
    private val exploreRepository: ExploreRepository,
) {
    suspend operator fun invoke(clusterId: String, nowMillis: Long) {
        val refreshedAt = exploreRepository.getLastRefreshedStream(clusterId).first()
        if (refreshedAt == null || nowMillis - refreshedAt > MAX_CACHE_AGE_MS) {
            exploreRepository.fetchAPIResources(clusterId)
        }
    }

    private companion object {
        const val MAX_CACHE_AGE_MS = 6 * 60 * 60 * 1000L
    }
}
