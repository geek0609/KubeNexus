package dev.hridaya.kubenexus.presentation.argocd.detail

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.resources.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.resources.ArgoDestination
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.presentation.testing.detailLoadersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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

    private fun createViewModel() = ArgoApplicationDetailViewModel(
        namespace = "argocd",
        name = "guestbook",
        detailLoaders = detailLoadersOf(testDispatcher, resources),
        dispatcherProvider = TestDispatcherProvider(testDispatcher),
    )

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
}
