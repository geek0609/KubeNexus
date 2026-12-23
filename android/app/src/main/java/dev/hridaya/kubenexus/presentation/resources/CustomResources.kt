package dev.hridaya.kubenexus.presentation.resources

import dev.hridaya.kubenexus.core.di.ApplicationScope
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.model.APIResource
import dev.hridaya.kubenexus.domain.model.resource.BUILT_IN_API_GROUPS
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.model.resource.ResourceType
import dev.hridaya.kubenexus.domain.repository.ExploreRepository
import dev.hridaya.kubenexus.domain.usecase.RefreshStaleAPIResourcesUseCase
import dev.hridaya.kubenexus.presentation.resources.kinds.GenericPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The custom resources among [apiResources], shown through the generic list and detail screens.
 *
 * shortcut: custom resources are told apart by their API group, not by listing the cluster's
 * CustomResourceDefinitions, so a CRD in a `*.k8s.io` group that is not named above shows too;
 * upgrade if that matters.
 */
fun customResourcePresentations(apiResources: List<APIResource>): List<GenericPresentation> =
    apiResources
        .asSequence()
        .map { it.copy(group = it.group.ifBlank { it.groupVersion.substringBefore('/', "") }) }
        .filter { it.group !in BUILT_IN_API_GROUPS && '/' !in it.name }
        .filter { "list" in it.verbs && "get" in it.verbs }
        .map { it.copy(version = it.version.ifBlank { it.groupVersion.substringAfter('/') }) }
        .distinctBy { "${it.group}/${it.name}" }
        .sortedBy { it.kind.lowercase() }
        .map { resource ->
            val gateway =
                GATEWAY_KINDS[resource.kind].takeIf { resource.group == GATEWAY_API_GROUP }
            GenericPresentation(
                kind = ResourceKinds.generic(
                    ResourceType(
                        group = resource.group,
                        version = resource.version,
                        plural = resource.name,
                        kind = resource.kind,
                        namespaced = resource.namespaced,
                    ),
                ),
                title = gateway?.title ?: resource.kind,
                description = gateway?.description ?: resource.name,
                icon = gateway?.icon ?: AppIcons.Outlined.Extension,
                creatable = false,
            )
        }
        .toList()

/**
 * The custom resources of the active cluster. Unlike the kinds in [ResourceCatalog] they are only
 * known once the cluster has been asked: the cached API resources show at once, and asking again,
 * whenever the cluster changes, brings in ones installed since. A failed refresh keeps the cache.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class CustomResourceCatalog @Inject constructor(
    activeCluster: ActiveCluster,
    exploreRepository: ExploreRepository,
    private val refreshStale: RefreshStaleAPIResourcesUseCase,
    @ApplicationScope scope: CoroutineScope,
) {
    private val clusterId = activeCluster.state.map { it.cluster?.id }.distinctUntilChanged()

    val presentations: StateFlow<List<GenericPresentation>> = clusterId
        .flatMapLatest { id ->
            exploreRepository.getAPIResourcesStream(id).map(::customResourcePresentations)
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        scope.launch {
            clusterId.filterNotNull().collectLatest { refreshStale(it, System.currentTimeMillis()) }
        }
    }
}
