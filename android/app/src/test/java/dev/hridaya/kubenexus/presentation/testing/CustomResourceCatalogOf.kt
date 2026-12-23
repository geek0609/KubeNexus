package dev.hridaya.kubenexus.presentation.testing

import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.explore.ExploreRepository
import dev.hridaya.kubenexus.domain.explore.GetAPIResourcesUseCase
import dev.hridaya.kubenexus.domain.explore.RefreshStaleAPIResourcesUseCase
import dev.hridaya.kubenexus.domain.testing.FakeExploreRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.resources.CustomResourceCatalog
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/** The custom resources [explore] serves, followed on the test's [dispatcher]. */
fun customResourceCatalogOf(
    dispatcher: CoroutineDispatcher,
    explore: ExploreRepository = FakeExploreRepository(),
    activeCluster: ActiveCluster = activeClusterOf(dispatcher),
) = CustomResourceCatalog(
    activeCluster = activeCluster,
    getAPIResources = GetAPIResourcesUseCase(explore),
    refreshStale = RefreshStaleAPIResourcesUseCase(explore),
    scope = CoroutineScope(SupervisorJob() + dispatcher),
)
