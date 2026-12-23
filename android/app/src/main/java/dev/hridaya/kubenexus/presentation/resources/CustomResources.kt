package dev.hridaya.kubenexus.presentation.resources

import dev.hridaya.kubenexus.core.di.ApplicationScope
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.explore.APIResource
import dev.hridaya.kubenexus.domain.explore.GetAPIResourcesUseCase
import dev.hridaya.kubenexus.domain.explore.RefreshStaleAPIResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.BUILT_IN_API_GROUPS
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceType
import dev.hridaya.kubenexus.presentation.resources.kinds.ArgoApplicationsPresentation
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
 * The custom resources among [apiResources], shown through the generic list and detail screens
 * unless the kind has its own.
 *
 * shortcut: custom resources are told apart by their API group, not by listing the cluster's
 * CustomResourceDefinitions, so a CRD in a `*.k8s.io` group that is not named above shows too;
 * upgrade if that matters.
 */
fun customResourcePresentations(apiResources: List<APIResource>): List<ResourcePresentation<*>> =
    apiResources
        .asSequence()
        .map { it.copy(group = it.group.ifBlank { it.groupVersion.substringBefore('/', "") }) }
        .filter { it.group !in BUILT_IN_API_GROUPS && '/' !in it.name }
        .filter { "list" in it.verbs && "get" in it.verbs }
        .map { it.copy(version = it.version.ifBlank { it.groupVersion.substringAfter('/') }) }
        .distinctBy { "${it.group}/${it.name}" }
        .sortedBy { it.kind.lowercase() }
        .map { resource ->
            presentationOf(
                ResourceType(
                    group = resource.group,
                    version = resource.version,
                    plural = resource.name,
                    kind = resource.kind,
                    namespaced = resource.namespaced,
                ),
            )
        }
        .toList()

private fun presentationOf(type: ResourceType): ResourcePresentation<*> {
    if (type == ArgoApplicationsPresentation.kind.type) return ArgoApplicationsPresentation
    val known = type.knownApi?.kinds?.get(type.kind)
    return GenericPresentation(
        kind = ResourceKinds.generic(type),
        title = known?.title ?: type.kind,
        description = known?.description ?: type.plural,
        icon = known?.icon ?: AppIcons.Outlined.Extension,
        creatable = false,
    )
}

/**
 * The custom resources of the active cluster. Unlike the kinds in [ResourceCatalog] they are only
 * known once the cluster has been asked: the cached API resources show at once, and asking again,
 * whenever the cluster changes, brings in ones installed since. A failed refresh keeps the cache.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class CustomResourceCatalog @Inject constructor(
    activeCluster: ActiveCluster,
    getAPIResources: GetAPIResourcesUseCase,
    private val refreshStale: RefreshStaleAPIResourcesUseCase,
    @ApplicationScope scope: CoroutineScope,
) {
    private val clusterId = activeCluster.state.map { it.cluster?.id }.distinctUntilChanged()

    val presentations: StateFlow<List<ResourcePresentation<*>>> = clusterId
        .flatMapLatest { id ->
            getAPIResources.getStream(id).map(::customResourcePresentations)
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        scope.launch {
            clusterId.filterNotNull().collectLatest { refreshStale(it, System.currentTimeMillis()) }
        }
    }
}
