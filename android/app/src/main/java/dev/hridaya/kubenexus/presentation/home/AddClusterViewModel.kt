package dev.hridaya.kubenexus.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.usecase.AddClusterUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The add-cluster sheet: its form, and saving the cluster. Saving makes the new cluster
 * active, which [HomeViewModel] picks up from the database like any other change.
 */
@HiltViewModel
class AddClusterViewModel @Inject constructor(
    private val addClusterUseCase: AddClusterUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddClusterUiState())
    val uiState: StateFlow<AddClusterUiState> = _uiState.asStateFlow()

    private val _effects = Channel<HomeUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun onAction(action: AddClusterUiAction) {
        when (action) {
            AddClusterUiAction.Open -> _uiState.update { AddClusterUiState(isSheetOpen = true) }

            AddClusterUiAction.Dismiss -> if (!_uiState.value.isConnecting) {
                _uiState.update { it.copy(isSheetOpen = false, kubeconfigError = null) }
            }

            is AddClusterUiAction.KubeconfigInputChanged ->
                _uiState.update { it.copy(kubeconfigInput = action.text, kubeconfigError = null) }

            is AddClusterUiAction.ClusterNameChanged ->
                _uiState.update { it.copy(customClusterName = action.name) }

            is AddClusterUiAction.FileImported -> {
                val inferredName = action.fileName?.substringBeforeLast(".").orEmpty()
                _uiState.update {
                    it.copy(
                        kubeconfigInput = action.content,
                        customClusterName = it.customClusterName.ifBlank { inferredName },
                        kubeconfigError = null,
                    )
                }
            }

            is AddClusterUiAction.FileImportFailed ->
                _uiState.update { it.copy(kubeconfigError = action.message) }

            AddClusterUiAction.Submit -> submit()

            AddClusterUiAction.DismissErrorDialog -> _uiState.update { it.copy(errorDialogData = null) }
        }
    }

    suspend fun connectionUrl() = addClusterUseCase.connectionUrl(_uiState.value.kubeconfigInput)

    private fun submit() {
        val input = _uiState.value.kubeconfigInput.trim()
        if (input.isBlank()) {
            _uiState.update { it.copy(kubeconfigError = "Paste or import a valid kubeconfig") }
            return
        }

        _uiState.update { it.copy(isConnecting = true, kubeconfigError = null) }

        viewModelScope.launch(dispatcherProvider.main) {
            val result = addClusterUseCase(
                kubeconfigRaw = input,
                customName = _uiState.value.customClusterName.ifBlank { null },
                setAsActive = true,
            )

            when (result) {
                is Result.Success -> {
                    _uiState.update { AddClusterUiState() }
                    _effects.send(HomeUiEffect.ShowMessage("Connected to ${result.data.name}"))
                    _effects.send(HomeUiEffect.NavigateToHome)
                }

                is Result.Error -> _uiState.update {
                    it.copy(
                        isConnecting = false,
                        errorDialogData = ErrorDialogData(
                            title = "Cluster Connection Failed",
                            errorMessage = "Couldn't connect. Check the kubeconfig and your network.",
                            rawErrorTrace = result.error.message,
                        ),
                    )
                }
            }
        }
    }
}
