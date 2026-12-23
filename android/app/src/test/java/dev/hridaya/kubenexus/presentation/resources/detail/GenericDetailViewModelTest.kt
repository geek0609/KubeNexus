package dev.hridaya.kubenexus.presentation.resources.detail

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.APIResource
import dev.hridaya.kubenexus.domain.model.ResourceExplain
import dev.hridaya.kubenexus.domain.model.ResourceField
import dev.hridaya.kubenexus.domain.model.resource.DataEntry
import dev.hridaya.kubenexus.domain.model.resource.GenericKind
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.repository.ExploreRepository
import dev.hridaya.kubenexus.domain.usecase.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.ExplainResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.GetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.usecase.GetEventsUseCase
import dev.hridaya.kubenexus.domain.usecase.GetRelatedPodsUseCase
import dev.hridaya.kubenexus.presentation.testing.FakeClusterRepository
import dev.hridaya.kubenexus.presentation.testing.FakeResourceRepository
import dev.hridaya.kubenexus.presentation.testing.TestDispatcherProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GenericDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val resources = FakeResourceRepository()
    private val explore = FakeExploreRepository()

    private val secret = GenericObjectDetails(
        name = "db",
        namespace = "default",
        creationTimestampMillis = 1000L,
        labels = emptyMap(),
        annotations = emptyMap(),
        type = "Opaque",
        entries = listOf(DataEntry(key = "password", value = "hunter2", sizeBytes = 7)),
        sensitive = true,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(kind: GenericKind = ResourceKinds.Secrets) = GenericDetailViewModel(
        kind = kind,
        namespace = "default",
        name = "db",
        getActiveClusterUseCase = GetActiveClusterUseCase(
            FakeClusterRepository(),
            TestDispatcherProvider(testDispatcher),
        ),
        describeResource = DescribeResourceUseCase(resources),
        explainResource = ExplainResourceUseCase(explore),
        getEvents = GetEventsUseCase(resources),
        getRelatedPods = GetRelatedPodsUseCase(resources),
        dispatcherProvider = TestDispatcherProvider(testDispatcher),
    )

    @Test
    fun `describes the object of the kind it was opened for`() = runTest(testDispatcher) {
        resources.givenDescribe(ResourceKinds.Secrets, Result.Success(secret))

        val viewModel = createViewModel()
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(secret, state.details)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        val call = resources.describeCalls.single()
        assertEquals(ResourceKinds.Secrets, call.kind)
        assertEquals("default", call.namespace)
        assertEquals("db", call.name)
    }

    @Test
    fun `shows the reason when the object cannot be read`() = runTest(testDispatcher) {
        val forbidden = "secrets \"db\" is forbidden: User cannot get resource"
        resources.givenDescribe(ResourceKinds.Secrets, Result.Error(AppError.Network(forbidden)))

        val viewModel = createViewModel()
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.details)
        assertFalse(state.isLoading)
        assertEquals(forbidden, state.errorMessage)
    }

    @Test
    fun `a failed refresh keeps what was already shown`() = runTest(testDispatcher) {
        resources.givenDescribe(ResourceKinds.Secrets, Result.Success(secret))
        val viewModel = createViewModel()
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        resources.givenDescribe(ResourceKinds.Secrets, Result.Error(AppError.Network("offline")))
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(secret, state.details)
        assertNull(state.errorMessage)
        assertTrue(state.staleNotice != null)
        assertFalse(state.isRefreshing)
    }

    private fun explainWith(vararg fields: String) {
        explore.explain = Result.Success(
            ResourceExplain(
                kind = "X",
                description = "",
                fields = fields.map { ResourceField(it, "object", "") },
            ),
        )
    }

    @Test
    fun `a kind with a data map is edited as entries`() = runTest(testDispatcher) {
        explainWith("data", "metadata")
        resources.givenDescribe(
            ResourceKinds.ConfigMaps,
            Result.Success(secret.copy(sensitive = false))
        )

        val viewModel = createViewModel(ResourceKinds.ConfigMaps)
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        assertEquals(EditMode.DataEntries, viewModel.uiState.value.editMode)
    }

    @Test
    fun `a kind without a data map is edited as a manifest`() = runTest(testDispatcher) {
        explainWith("spec", "status")
        resources.givenDescribe(ResourceKinds.Jobs, Result.Success(secret.copy(sensitive = false)))

        val viewModel = createViewModel(ResourceKinds.Jobs)
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        assertEquals(EditMode.Manifest, viewModel.uiState.value.editMode)
    }

    @Test
    fun `a secret whose schema is unknown has no editor`() = runTest(testDispatcher) {
        explore.explain = Result.Error(AppError.Network("offline"))
        resources.givenDescribe(ResourceKinds.Secrets, Result.Success(secret))

        val viewModel = createViewModel()
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.editMode)
    }

    private class FakeExploreRepository : ExploreRepository {
        var explain: Result<ResourceExplain> = Result.Error(AppError.Network("unset"))

        override suspend fun explainResource(
            clusterId: String?,
            resourceOrKind: String,
            groupVersion: String,
            forceRefresh: Boolean,
        ) = explain

        override fun getAPIResourcesStream(clusterId: String?): Flow<List<APIResource>> =
            emptyFlow()

        override fun getLastRefreshedStream(clusterId: String?): Flow<Long?> = emptyFlow()
        override suspend fun fetchAPIResources(clusterId: String?): Result<List<APIResource>> =
            Result.Success(emptyList())

        override fun getExplainedResourceStream(
            clusterId: String?,
            resourceOrKind: String,
            groupVersion: String,
        ): Flow<ResourceExplain?> = emptyFlow()

        override suspend fun getCachedExplainedResource(
            clusterId: String?,
            resourceOrKind: String,
            groupVersion: String,
        ): ResourceExplain? = null
    }
}
