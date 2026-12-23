package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/**
 * Lists live objects of one kind, without watching it. The labels narrow the list the way a
 * Deployment or Service selects its pods, so without any it holds the whole scope.
 */
class ListResourcesUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun <S : KubeObjectSummary> invoke(
        clusterId: String?,
        kind: ResourceKind<S, *>,
        scope: NamespaceScope,
        matchLabels: Map<String, String>,
    ): Result<List<S>> = resourceRepository.list(clusterId, kind, scope, matchLabels)
}
