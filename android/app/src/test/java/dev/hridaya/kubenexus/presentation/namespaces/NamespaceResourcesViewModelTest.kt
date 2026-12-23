package dev.hridaya.kubenexus.presentation.namespaces

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.resources.GenericObjectSummary
import dev.hridaya.kubenexus.domain.resources.GetNamespaceEventsUseCase
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.ObserveResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.domain.resources.ServiceSummary
import dev.hridaya.kubenexus.domain.resources.SyncResourcesUseCase
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.testing.customResourceCatalogOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NamespaceResourcesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val resources = FakeResourceRepository()
    private val activeCluster = activeClusterOf(testDispatcher)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vmTest(block: suspend TestScope.(NamespaceResourcesViewModel) -> Unit) =
        runTest(testDispatcher) {
            val viewModel = NamespaceResourcesViewModel(
                namespace = "team-a",
                activeCluster = activeCluster,
                observeResources = ObserveResourcesUseCase(resources),
                syncResources = SyncResourcesUseCase(resources),
                getNamespaceEvents = GetNamespaceEventsUseCase(resources),
                customResourceCatalog = customResourceCatalogOf(testDispatcher),
                dispatcherProvider = TestDispatcherProvider(testDispatcher),
            )
            try {
                backgroundScope.launch { viewModel.uiState.collect {} }
                advanceUntilIdle()
                block(viewModel)
            } finally {
                viewModel.viewModelScope.cancel()
            }
        }

    private fun service(name: String, namespace: String) = ServiceSummary(
        id = "${namespace}_$name",
        name = name,
        namespace = namespace,
        type = "ClusterIP",
        clusterIP = "10.96.0.1",
        ports = listOf(ServicePortDetail(80, 8080, null, "TCP", "http")),
        creationTimestampMillis = 0L,
    )

    private fun configMap(name: String, namespace: String) =
        GenericObjectSummary("${namespace}_$name", name, namespace, null)

    @Test
    fun `only kinds with objects in the namespace are listed, with those objects`() =
        vmTest { viewModel ->
            resources.givenCached(
                ResourceKinds.Services,
                listOf(service("web", "team-a"), service("api", "team-b")),
            )
            resources.givenCached(ResourceKinds.ConfigMaps, listOf(configMap("settings", "team-a")))
            advanceUntilIdle()

            val sections = viewModel.uiState.value.sections
            assertEquals(listOf("Services", "ConfigMaps"), sections.map { it.presentation.title })
            assertEquals(listOf("web"), sections.first().rows.map { it.name })
            assertEquals(2, viewModel.uiState.value.objectCount)
        }

    @Test
    fun `every namespaced kind is synced for the namespace, and cluster-scoped kinds are not`() =
        vmTest {
            val namespaced = ResourceCatalog.all.filter { it.namespaced }.map { it.kind }

            assertEquals(namespaced.toSet(), resources.syncCalls.map { it.kind }.toSet())
            assertTrue(resources.syncCalls.all { it.scope == NamespaceScope.Only("team-a") })
            assertFalse(resources.syncCalls.any { it.kind == ResourceKinds.Namespaces })
        }

    @Test
    fun `a kind that fails to refresh is counted and the rest still show`() = vmTest { viewModel ->
        resources.givenCached(ResourceKinds.ConfigMaps, listOf(configMap("settings", "team-a")))
        resources.syncResult = Result.Error(AppError.Network("offline"))

        viewModel.onAction(NamespaceResourcesUiAction.Refresh)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(ResourceCatalog.all.count { it.namespaced }, state.failedKinds)
        assertEquals(1, state.sections.size)
        assertFalse(state.isLoading)
    }
}
