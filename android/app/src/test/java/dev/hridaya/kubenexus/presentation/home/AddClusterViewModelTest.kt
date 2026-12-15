package dev.hridaya.kubenexus.presentation.home

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.usecase.AddClusterUseCase
import dev.hridaya.kubenexus.presentation.testing.FakeClusterRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddClusterViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val dispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = testDispatcher
        override val io: CoroutineDispatcher = testDispatcher
        override val default: CoroutineDispatcher = testDispatcher
        override val unconfined: CoroutineDispatcher = testDispatcher
    }

    private val repository = FakeClusterRepository()
    private lateinit var viewModel: AddClusterViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = AddClusterViewModel(AddClusterUseCase(repository, dispatchers), dispatchers)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `opening the sheet starts from an empty form`() {
        viewModel.onAction(AddClusterUiAction.Open)

        assertEquals(AddClusterUiState(isSheetOpen = true), viewModel.uiState.value)
    }

    @Test
    fun `a failed file import is shown on the kubeconfig field until the input changes`() {
        viewModel.onAction(AddClusterUiAction.Open)
        viewModel.onAction(AddClusterUiAction.FileImportFailed("That file is larger than 1 MB"))

        assertEquals("That file is larger than 1 MB", viewModel.uiState.value.kubeconfigError)

        viewModel.onAction(AddClusterUiAction.KubeconfigInputChanged("apiVersion: v1"))

        assertNull(viewModel.uiState.value.kubeconfigError)
    }

    @Test
    fun `an imported file fills the form and names the cluster after the file`() {
        viewModel.onAction(AddClusterUiAction.FileImported("apiVersion: v1", "prod.yaml"))

        assertEquals("apiVersion: v1", viewModel.uiState.value.kubeconfigInput)
        assertEquals("prod", viewModel.uiState.value.customClusterName)
    }

    @Test
    fun `submitting a blank kubeconfig sets an error`() = runTest(testDispatcher) {
        viewModel.onAction(AddClusterUiAction.Open)
        viewModel.onAction(AddClusterUiAction.Submit)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.kubeconfigError)
        assertFalse(viewModel.uiState.value.isConnecting)
    }

    @Test
    fun `a saved cluster closes the sheet and reports success`() = runTest(testDispatcher) {
        val effects = mutableListOf<HomeUiEffect>()
        val job = launch { viewModel.effects.collect { effects += it } }
        advanceUntilIdle()
        viewModel.onAction(AddClusterUiAction.Open)
        viewModel.onAction(AddClusterUiAction.KubeconfigInputChanged("apiVersion: v1"))

        viewModel.onAction(AddClusterUiAction.Submit)
        advanceUntilIdle()

        assertEquals(AddClusterUiState(), viewModel.uiState.value)
        assertEquals(
            listOf(
                HomeUiEffect.ShowMessage("Connected to cluster 'test-cluster' successfully!"),
                HomeUiEffect.NavigateToHome,
            ),
            effects,
        )
        job.cancel()
    }

    @Test
    fun `a failed save keeps the form and shows the error dialog`() = runTest(testDispatcher) {
        repository.addResult = Result.Error(AppError.Unknown("x509: unknown authority"))
        viewModel.onAction(AddClusterUiAction.Open)
        viewModel.onAction(AddClusterUiAction.KubeconfigInputChanged("apiVersion: v1"))

        viewModel.onAction(AddClusterUiAction.Submit)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isSheetOpen)
        assertFalse(state.isConnecting)
        assertEquals("apiVersion: v1", state.kubeconfigInput)
        assertEquals("x509: unknown authority", state.errorDialogData?.rawErrorTrace)

        viewModel.onAction(AddClusterUiAction.DismissErrorDialog)
        assertNull(viewModel.uiState.value.errorDialogData)
    }
}
