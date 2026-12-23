package dev.hridaya.kubenexus.presentation.home

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.Cluster
import dev.hridaya.kubenexus.domain.model.ClusterConnectionStatus
import dev.hridaya.kubenexus.domain.model.ClusterInfo
import dev.hridaya.kubenexus.domain.model.resource.NamespaceScope
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.usecase.AddClusterUseCase
import dev.hridaya.kubenexus.domain.usecase.CheckClusterHealthUseCase
import dev.hridaya.kubenexus.domain.usecase.ClearCachedDataUseCase
import dev.hridaya.kubenexus.domain.usecase.DeleteClusterUseCase
import dev.hridaya.kubenexus.domain.usecase.GetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.usecase.GetClusterInfoUseCase
import dev.hridaya.kubenexus.domain.usecase.GetClustersUseCase
import dev.hridaya.kubenexus.domain.usecase.GetNamespacesUseCase
import dev.hridaya.kubenexus.domain.usecase.ObserveLastSyncedUseCase
import dev.hridaya.kubenexus.domain.usecase.RefreshWorkloadsUseCase
import dev.hridaya.kubenexus.domain.usecase.SetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.usecase.TestClusterConnectionUseCase
import dev.hridaya.kubenexus.domain.usecase.UpdateClusterNameUseCase
import dev.hridaya.kubenexus.presentation.testing.FakeClusterRepository
import dev.hridaya.kubenexus.presentation.testing.FakeNamespaceRepository
import dev.hridaya.kubenexus.presentation.testing.FakeResourceRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testDispatcherProvider = object : DispatcherProvider {
        override val main: CoroutineDispatcher = testDispatcher
        override val io: CoroutineDispatcher = testDispatcher
        override val default: CoroutineDispatcher = testDispatcher
        override val unconfined: CoroutineDispatcher = testDispatcher
    }

    private lateinit var fakeClusterRepository: FakeClusterRepository
    private val resources = FakeResourceRepository()
    private val namespaces =
        FakeNamespaceRepository(names = listOf("default", "kube-system", "monitoring"))
    private val onlineFlow = MutableStateFlow(true)
    private val fakeNetworkMonitor =
        object : NetworkMonitor {
            override val isOnline: Flow<Boolean> = onlineFlow
        }
    private lateinit var viewModel: HomeViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeClusterRepository = FakeClusterRepository(emptyList())
        resources.lastSynced.value = 1_700_000_000_000L
        resources.onSync = {
            resources.lastSynced.value = System.currentTimeMillis()
            resources.syncResult
        }
        onlineFlow.value = true
        viewModel = HomeViewModel(
            getClustersUseCase = GetClustersUseCase(fakeClusterRepository, testDispatcherProvider),
            getActiveClusterUseCase = GetActiveClusterUseCase(
                fakeClusterRepository,
                testDispatcherProvider,
            ),
            getNamespacesUseCase = GetNamespacesUseCase(namespaces),
            observeLastSynced = ObserveLastSyncedUseCase(resources),
            refreshWorkloadsUseCase = RefreshWorkloadsUseCase(namespaces, resources),
            setActiveClusterUseCase = SetActiveClusterUseCase(fakeClusterRepository),
            deleteClusterUseCase = DeleteClusterUseCase(fakeClusterRepository),
            clearCachedDataUseCase = ClearCachedDataUseCase(fakeClusterRepository),
            updateClusterNameUseCase = UpdateClusterNameUseCase(fakeClusterRepository),
            testClusterConnectionUseCase = TestClusterConnectionUseCase(fakeClusterRepository),
            checkClusterHealthUseCase = CheckClusterHealthUseCase(fakeClusterRepository),
            getClusterInfoUseCase = GetClusterInfoUseCase(fakeClusterRepository),
            networkMonitor = fakeNetworkMonitor,
            dispatcherProvider = testDispatcherProvider,
        )
    }

    private suspend fun addCluster(kubeconfig: String) {
        AddClusterUseCase(fakeClusterRepository)(kubeconfig)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `clusters are reported loaded only once they have been read`() = runTest(testDispatcher) {
        assertFalse(viewModel.clustersLoaded.value)

        advanceUntilIdle()

        assertTrue(viewModel.clustersLoaded.value)
    }

    @Test
    fun `initial state starts with loading false and empty clusters`() = runTest(testDispatcher) {
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.clusters.isEmpty())
        assertEquals(null, state.activeCluster)
        assertEquals(ClusterConnectionStatus.OFFLINE, state.clusterConnectionStatus)
    }

    @Test
    fun `OpenFabMenu and DismissFabMenu update state`() {
        viewModel.onAction(HomeUiAction.OpenFabMenu)
        assertTrue(viewModel.uiState.value.showFabMenu)

        viewModel.onAction(HomeUiAction.DismissFabMenu)
        assertFalse(viewModel.uiState.value.showFabMenu)
    }

    @Test
    fun `a newly added cluster becomes active and has its pods fetched the first time`() =
        runTest(testDispatcher) {
            val validYaml = """
            apiVersion: v1
            kind: Config
            clusters:
            - cluster:
                server: https://127.0.0.1:6443
              name: test-cluster
            current-context: test-cluster
        """.trimIndent()

            resources.lastSynced.value = null
            addCluster(validYaml)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(1, state.clusters.size)
            assertEquals("test-cluster", state.activeCluster?.name)
            assertTrue(resources.syncCalls.any { it.clusterId == state.activeCluster?.id && it.kind == ResourceKinds.Pods })
            assertEquals(ClusterConnectionStatus.CONNECTED, state.clusterConnectionStatus)
        }

    @Test
    fun `RefreshWorkloads triggers refresh and updates lastRefreshedAt`() =
        runTest(testDispatcher) {
            val validYaml = """
            apiVersion: v1
            kind: Config
            clusters:
            - cluster:
                server: https://127.0.0.1:6443
              name: test-cluster
            current-context: test-cluster
        """.trimIndent()

            addCluster(validYaml)
            advanceUntilIdle()

            viewModel.onAction(HomeUiAction.RefreshWorkloads)
            advanceUntilIdle()

            val afterRefresh = viewModel.uiState.value.lastRefreshedAt
            assertFalse(viewModel.uiState.value.isRefreshing)
            assertNotNull(afterRefresh)
        }

    @Test
    fun `network reconnection brings the cluster back online without refetching`() =
        runTest(testDispatcher) {
            val validYaml = """
            apiVersion: v1
            kind: Config
            clusters:
            - cluster:
                server: https://127.0.0.1:6443
              name: test-cluster
            current-context: test-cluster
        """.trimIndent()

            addCluster(validYaml)
            advanceUntilIdle()

            // Network goes offline
            onlineFlow.value = false
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isOnline)
            assertEquals(
                ClusterConnectionStatus.DISCONNECTED,
                viewModel.uiState.value.clusterConnectionStatus,
            )

            // Network comes back online
            val syncsBefore = resources.syncCalls.size
            onlineFlow.value = true
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isOnline)
            assertNotNull(viewModel.uiState.value.activeCluster)
            assertEquals(
                ClusterConnectionStatus.CONNECTED,
                viewModel.uiState.value.clusterConnectionStatus,
            )
            assertEquals(syncsBefore, resources.syncCalls.size)
        }

    @Test
    fun `a failed switch leaves the current cluster active and connected`() =
        runTest(testDispatcher) {
            fakeClusterRepository.clustersFlow.value = listOf(
                Cluster(
                    id = "a",
                    name = "a",
                    serverUrl = "https://a:6443",
                    contextName = "a",
                    isActive = true
                ),
                Cluster(id = "b", name = "b", serverUrl = "https://b:6443", contextName = "b"),
            )
            advanceUntilIdle()
            fakeClusterRepository.setActiveResult = Result.Error(AppError.Network("b is down"))

            viewModel.onAction(HomeUiAction.SelectClusterClicked("b"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("a", state.activeCluster?.id)
            assertEquals(ClusterConnectionStatus.CONNECTED, state.clusterConnectionStatus)
            assertEquals("b is down", state.errorDialogData?.rawErrorTrace)
        }

    @Test
    fun `a failed first switch leaves no cluster connected`() = runTest(testDispatcher) {
        fakeClusterRepository.clustersFlow.value = listOf(
            Cluster(id = "b", name = "b", serverUrl = "https://b:6443", contextName = "b"),
        )
        advanceUntilIdle()
        fakeClusterRepository.setActiveResult = Result.Error(AppError.Network("b is down"))

        viewModel.onAction(HomeUiAction.SelectClusterClicked("b"))
        advanceUntilIdle()

        assertEquals(
            ClusterConnectionStatus.OFFLINE,
            viewModel.uiState.value.clusterConnectionStatus,
        )
    }

    @Test
    fun `ShowClusterInfo loads the nodes and DismissClusterInfo closes the sheet`() =
        runTest(testDispatcher) {
            val info = ClusterInfo(emptyList(), metricsAvailable = true)
            fakeClusterRepository.infoResult = Result.Success(info)

            viewModel.onAction(HomeUiAction.ShowClusterInfo(FakeClusterRepository.DEFAULT_CLUSTER))
            assertTrue(viewModel.uiState.value.clusterInfo!!.isLoading)
            advanceUntilIdle()

            assertEquals(info, viewModel.uiState.value.clusterInfo!!.info)
            viewModel.onAction(HomeUiAction.DismissClusterInfo)
            assertEquals(null, viewModel.uiState.value.clusterInfo)
        }

    @Test
    fun `ShowClusterInfo reports a failed load`() = runTest(testDispatcher) {
        fakeClusterRepository.infoResult = Result.Error(AppError.Network("no route"))

        viewModel.onAction(HomeUiAction.ShowClusterInfo(FakeClusterRepository.DEFAULT_CLUSTER))
        advanceUntilIdle()

        assertEquals("no route", viewModel.uiState.value.clusterInfo!!.error)
    }

    @Test
    fun `test cluster connection clears its status upon completion`() =
        runTest(testDispatcher) {
            val validYaml = """
                apiVersion: v1
                kind: Config
                clusters:
                - cluster:
                    server: https://127.0.0.1:6443
                  name: test-cluster
            """.trimIndent()

            addCluster(validYaml)
            advanceUntilIdle()

            val clusterId = viewModel.uiState.value.activeCluster?.id ?: ""
            viewModel.onAction(HomeUiAction.TestClusterConnectionClicked(clusterId))

            // After execution and delay
            advanceUntilIdle()

            assertEquals(null, viewModel.uiState.value.clusterTestStatuses[clusterId])
            assertEquals(
                ClusterConnectionStatus.CONNECTED,
                viewModel.uiState.value.clusterConnectionStatus
            )
        }

    @Test
    fun `observing active cluster triggers health check and updates status`() =
        runTest(testDispatcher) {
            val validYaml = """
                apiVersion: v1
                kind: Config
                clusters:
                - cluster:
                    server: https://127.0.0.1:6443
                  name: test-cluster
            """.trimIndent()

            addCluster(validYaml)
            advanceUntilIdle()

            assertEquals(
                ClusterConnectionStatus.CONNECTED,
                viewModel.uiState.value.clusterConnectionStatus
            )
        }

    @Test
    fun `clearing cached data keeps clusters and confirms`() = runTest(testDispatcher) {
        val toasts = mutableListOf<String>()
        val job = launch {
            viewModel.effects.collect { if (it is HomeUiEffect.ShowMessage) toasts += it.message }
        }
        advanceUntilIdle()
        val clustersBefore = fakeClusterRepository.clustersFlow.value

        viewModel.onAction(HomeUiAction.ClearCachedData)
        advanceUntilIdle()

        assertTrue(fakeClusterRepository.cacheCleared)
        assertEquals(clustersBefore, fakeClusterRepository.clustersFlow.value)
        assertTrue(toasts.any { it.startsWith("Cached cluster data cleared") })
        job.cancel()
    }

    @Test
    fun `switching clusters syncs pods for the new cluster`() = runTest(testDispatcher) {
        fakeClusterRepository.clustersFlow.value = listOf(
            Cluster(
                id = "a",
                name = "a",
                serverUrl = "https://a:6443",
                contextName = "a",
                isActive = true
            ),
            Cluster(id = "b", name = "b", serverUrl = "https://b:6443", contextName = "b"),
        )
        advanceUntilIdle()
        resources.lastSynced.value = null
        fakeClusterRepository.setActiveCluster("b")
        advanceUntilIdle()

        assertEquals("b", viewModel.uiState.value.activeCluster?.id)
        val lastSyncOfB =
            resources.syncCalls.last { it.clusterId == "b" && it.kind == ResourceKinds.Pods }
        assertEquals(NamespaceScope.All, lastSyncOfB.scope)
        assertTrue(resources.syncCalls.none {
            it.clusterId == "b" && it.scope == NamespaceScope.Only(
                "kube-system"
            )
        })
    }

    // Switch from an unreachable cluster to a healthy one: the old cluster's slow failure must
    // not mark the new one disconnected or raise a toast about it.
    @Test
    fun `a slow refresh of the previous cluster does not overwrite the new one`() =
        runTest(testDispatcher) {
            val toasts = mutableListOf<String>()
            val job = launch {
                viewModel.effects.collect { if (it is HomeUiEffect.ShowMessage) toasts += it.message }
            }
            resources.onSync = { call ->
                if (call.clusterId == "a") {
                    delay(10_000L)
                    Result.Error(AppError.Network("timeout"))
                } else {
                    Result.Success(Unit)
                }
            }
            fakeClusterRepository.clustersFlow.value = listOf(
                Cluster(
                    id = "a",
                    name = "a",
                    serverUrl = "https://a:6443",
                    contextName = "a",
                    isActive = true
                ),
                Cluster(id = "b", name = "b", serverUrl = "https://b:6443", contextName = "b"),
            )
            runCurrent()

            fakeClusterRepository.setActiveCluster("b")
            advanceUntilIdle()

            assertEquals("b", viewModel.uiState.value.activeCluster?.id)
            assertEquals(
                ClusterConnectionStatus.CONNECTED,
                viewModel.uiState.value.clusterConnectionStatus
            )
            assertTrue(toasts.none { it.startsWith("Couldn't refresh the cluster") })
            job.cancel()
        }

    @Test
    fun `a health check that times out after a refresh does not disconnect the cluster`() =
        runTest(testDispatcher) {
            fakeClusterRepository.healthDelayMs = 30_000L
            fakeClusterRepository.healthResult = Result.Error(AppError.Network("timeout"))
            useClusters(activeId = "a")
            runCurrent()

            viewModel.onAction(HomeUiAction.RefreshWorkloads)
            advanceUntilIdle()

            assertEquals(
                ClusterConnectionStatus.CONNECTED,
                viewModel.uiState.value.clusterConnectionStatus,
            )
        }

    private fun usageOf(cpuUsed: Double, metrics: Boolean = true) =
        Result.Success(ClusterInfo(listOf(testNode(cpuUsed, 4.0)), metricsAvailable = metrics))

    private fun shownUsage() = viewModel.uiState.value.usage.map { it.percent }

    private fun useClusters(activeId: String) {
        fakeClusterRepository.clustersFlow.value = listOf("a", "b").map {
            Cluster(
                id = it,
                name = it,
                serverUrl = "https://$it:6443",
                contextName = it,
                isActive = it == activeId,
            )
        }
    }

    @Test
    fun `usage loads when the app opens and again on refresh`() = runTest(testDispatcher) {
        // Real refreshes take time, so the connection visibly goes through connecting.
        resources.onSync = { delay(100); Result.Success(Unit) }
        fakeClusterRepository.infoResult = usageOf(1.0)
        useClusters(activeId = "a")
        advanceUntilIdle()
        assertEquals(listOf("25%"), shownUsage())

        fakeClusterRepository.infoResult = usageOf(2.0)
        viewModel.onAction(HomeUiAction.RefreshWorkloads)
        runCurrent()
        assertEquals(listOf("25%"), shownUsage())
        advanceUntilIdle()

        assertEquals(listOf("50%"), shownUsage())
    }

    @Test
    fun `only a refresh the user asked for shows the refresh indicator`() =
        runTest(testDispatcher) {
            resources.lastSynced.value = null
            resources.onSync = { delay(100); Result.Success(Unit) }
            useClusters(activeId = "a")
            runCurrent()

            assertTrue(resources.syncCalls.isNotEmpty())
            assertFalse(viewModel.uiState.value.isRefreshing)
            advanceUntilIdle()

            viewModel.onAction(HomeUiAction.RefreshWorkloads)
            runCurrent()
            assertTrue(viewModel.uiState.value.isRefreshing)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isRefreshing)
        }

    @Test
    fun `usage is hidden while offline and returns on the next refresh`() =
        runTest(testDispatcher) {
            fakeClusterRepository.infoResult = usageOf(1.0)
            useClusters(activeId = "a")
            advanceUntilIdle()

            onlineFlow.value = false
            advanceUntilIdle()
            assertEquals(emptyList<String>(), shownUsage())

            onlineFlow.value = true
            viewModel.onAction(HomeUiAction.RefreshWorkloads)
            advanceUntilIdle()
            assertEquals(listOf("25%"), shownUsage())
        }

    @Test
    fun `usage of the previous cluster never shows on the next one`() = runTest(testDispatcher) {
        fakeClusterRepository.infoResult = usageOf(1.0)
        useClusters(activeId = "a")
        advanceUntilIdle()

        fakeClusterRepository.infoResult = Result.Error(AppError.Network("no route"))
        fakeClusterRepository.setActiveCluster("b")
        advanceUntilIdle()

        assertEquals(emptyList<String>(), shownUsage())
    }

    @Test
    fun `usage is hidden without a metrics server`() = runTest(testDispatcher) {
        fakeClusterRepository.infoResult = usageOf(1.0, metrics = false)
        useClusters(activeId = "a")
        advanceUntilIdle()

        assertEquals(emptyList<String>(), shownUsage())
    }
}
