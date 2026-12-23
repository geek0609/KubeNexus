package dev.hridaya.kubenexus.domain.pods

import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Follows a container's log. The flow fails with the reason when it cannot be opened or read. */
class StreamPodLogsUseCase @Inject constructor(private val podRepository: PodRepository) {
    operator fun invoke(
        clusterId: String?,
        container: ContainerRef,
        tailLines: Long,
    ): Flow<String> = podRepository.streamPodLogs(clusterId, container, tailLines)
}
