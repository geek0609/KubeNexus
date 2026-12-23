package dev.hridaya.kubenexus.domain.resources

import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Observes when one resource kind was last synced on a cluster, in epoch millis. */
class ObserveLastSyncedUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    operator fun invoke(clusterId: String?, kind: ResourceKind<*, *>): Flow<Long?> =
        resourceRepository.observeLastSynced(clusterId, kind)
}
