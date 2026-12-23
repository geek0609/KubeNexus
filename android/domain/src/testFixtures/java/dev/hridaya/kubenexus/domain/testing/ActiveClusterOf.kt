package dev.hridaya.kubenexus.domain.testing

import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.testing.FakeNetworkMonitor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.clusters.CheckClusterHealthUseCase
import dev.hridaya.kubenexus.domain.clusters.ClusterRepository
import dev.hridaya.kubenexus.domain.clusters.GetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.clusters.RefreshWorkloadsUseCase
import dev.hridaya.kubenexus.domain.clusters.SetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.clusters.TestClusterConnectionUseCase
import dev.hridaya.kubenexus.domain.namespaces.NamespaceRepository
import dev.hridaya.kubenexus.domain.resources.ResourceRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/** An [ActiveCluster] over fakes that runs on the test's [dispatcher]. */
fun activeClusterOf(
    dispatcher: CoroutineDispatcher,
    clusters: ClusterRepository = FakeClusterRepository(),
    resources: ResourceRepository = FakeResourceRepository(),
    namespaces: NamespaceRepository = FakeNamespaceRepository(),
    network: NetworkMonitor = FakeNetworkMonitor(),
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher),
): ActiveCluster = ActiveCluster(
    getActiveCluster = GetActiveClusterUseCase(clusters),
    setActiveCluster = SetActiveClusterUseCase(clusters),
    testConnection = TestClusterConnectionUseCase(clusters),
    checkHealth = CheckClusterHealthUseCase(clusters),
    refreshWorkloads = RefreshWorkloadsUseCase(namespaces, resources),
    networkMonitor = network,
    dispatcherProvider = TestDispatcherProvider(dispatcher),
    scope = scope,
)
