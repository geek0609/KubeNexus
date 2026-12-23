package dev.hridaya.kubenexus.presentation.argocd.detail

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.argocd.RefreshArgoApplicationUseCase
import dev.hridaya.kubenexus.domain.argocd.SyncArgoApplicationUseCase
import dev.hridaya.kubenexus.domain.resources.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.resources.ArgoDestination
import dev.hridaya.kubenexus.domain.resources.ArgoSyncPolicy
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.testing.detailLoadersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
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
class ArgoApplicationDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val resources = FakeResourceRepository()

    private val guestbook = ArgoApplicationDetails(
        manifest = GenericObjectDetails(
            name = "guestbook",
            namespace = "argocd",
            creationTimestampMillis = 1000L,
            labels = emptyMap(),
            annotations = emptyMap(),
            type = null,
            entries = emptyList(),
            sensitive = false,
        ),
        healthStatus = "Healthy",
        healthMessage = null,
        syncStatus = "OutOfSync",
        project = "default",
        sources = emptyList(),
        destination = ArgoDestination(server = null, clusterName = "in-cluster", namespace = null),
        lastOperation = null,
        operationInProgress = false,
        isDeleting = false,
        resourceVersion = "7",
        syncPolicy = ArgoSyncPolicy(),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        resources.givenDescribe(ResourceKinds.ArgoApplications, Result.Success(guestbook))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): ArgoApplicationDetailViewModel {
        val activeCluster = activeClusterOf(testDispatcher)
        return ArgoApplicationDetailViewModel(
            namespace = "argocd",
            name = "guestbook",
            activeCluster = activeCluster,
            detailLoaders = detailLoadersOf(testDispatcher, resources, activeCluster),
            refreshApplication = RefreshArgoApplicationUseCase(resources),
            syncApplication = SyncArgoApplicationUseCase(resources),
            dispatcherProvider = TestDispatcherProvider(testDispatcher),
        )
    }

    @Test
    fun `loads the application and its events`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.onAction(ArgoApplicationDetailUiAction.Reload)
        advanceUntilIdle()

        val detail = viewModel.uiState.value.detail
        assertEquals(guestbook, detail.details)
        assertEquals(Result.Success(emptyList<Any>()), detail.events)
        val call = resources.describeCalls.single()
        assertEquals("argocd", call.namespace)
        assertEquals("guestbook", call.name)
    }

    @Test
    fun `sync waits for confirmation, then reloads the application`() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        viewModel.onAction(ArgoApplicationDetailUiAction.OpenSyncDialog)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.showSyncDialog)
        assertTrue(resources.patchCalls.isEmpty())

        viewModel.onAction(ArgoApplicationDetailUiAction.ConfirmSync)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showSyncDialog)
        assertFalse(viewModel.uiState.value.isMutating)
        assertTrue("\"operation\"" in resources.patchCalls.single().mergePatch)
        assertEquals(guestbook, viewModel.uiState.value.detail.details)
        assertEquals(
            ArgoApplicationDetailUiEffect.ShowMessage("Syncing \"guestbook\""),
            viewModel.effects.first(),
        )
    }

    @Test
    fun `a dismissed sync changes nothing`() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        viewModel.onAction(ArgoApplicationDetailUiAction.OpenSyncDialog)
        viewModel.onAction(ArgoApplicationDetailUiAction.DismissSyncDialog)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showSyncDialog)
        assertTrue(resources.patchCalls.isEmpty())
    }

    @Test
    fun `a failed refresh of the application says why`() = runTest(testDispatcher) {
        resources.patchResult = Result.Error(AppError.Network("forbidden"))
        val viewModel = createViewModel()

        viewModel.onAction(ArgoApplicationDetailUiAction.RefreshApplication)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isMutating)
        assertEquals(
            ArgoApplicationDetailUiEffect.ShowMessage("forbidden"),
            viewModel.effects.first(),
        )
    }

    @Test
    fun `a second action is ignored while one is running`() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        viewModel.onAction(ArgoApplicationDetailUiAction.RefreshApplication)
        viewModel.onAction(ArgoApplicationDetailUiAction.RefreshApplication)
        advanceUntilIdle()

        assertEquals(1, resources.patchCalls.size)
    }
}
