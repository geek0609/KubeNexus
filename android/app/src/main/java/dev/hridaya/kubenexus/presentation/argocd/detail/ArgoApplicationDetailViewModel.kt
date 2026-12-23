package dev.hridaya.kubenexus.presentation.argocd.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.argocd.RefreshArgoApplicationUseCase
import dev.hridaya.kubenexus.domain.argocd.SyncArgoApplicationUseCase
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.resources.detail.DetailLoaders
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Detail screen for one Argo CD Application. It is refreshed and synced by asking the controller
 * through the Kubernetes API, so no Argo CD login is needed.
 */
@HiltViewModel(assistedFactory = ArgoApplicationDetailViewModel.Factory::class)
class ArgoApplicationDetailViewModel @AssistedInject constructor(
    @Assisted("namespace") private val namespace: String,
    @Assisted("name") private val name: String,
    private val activeCluster: ActiveCluster,
    detailLoaders: DetailLoaders,
    private val refreshApplication: RefreshArgoApplicationUseCase,
    private val syncApplication: SyncArgoApplicationUseCase,
    dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("namespace") namespace: String,
            @Assisted("name") name: String,
        ): ArgoApplicationDetailViewModel
    }

    private val _uiState =
        MutableStateFlow(ArgoApplicationDetailUiState(name = name, namespace = namespace))
    val uiState: StateFlow<ArgoApplicationDetailUiState> = _uiState.asStateFlow()

    private val application = detailLoaders.create(
        scope = viewModelScope,
        kind = ResourceKinds.ArgoApplications,
        namespace = namespace,
        name = name,
        withEvents = true,
    )

    private val _effects = Channel<ArgoApplicationDetailUiEffect>(Channel.BUFFERED)
    val effects: Flow<ArgoApplicationDetailUiEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch(dispatcherProvider.main) {
            application.state.collect { detail -> _uiState.update { it.copy(detail = detail) } }
        }
    }

    fun onAction(action: ArgoApplicationDetailUiAction) {
        when (action) {
            ArgoApplicationDetailUiAction.Reload -> application.load()
            ArgoApplicationDetailUiAction.LoadEvents -> application.loadEvents()
            ArgoApplicationDetailUiAction.RefreshApplication ->
                mutate(successMessage = "Refreshing \"$name\"") { clusterId ->
                    refreshApplication(clusterId, namespace, name)
                }

            ArgoApplicationDetailUiAction.OpenSyncDialog ->
                _uiState.update { it.copy(showSyncDialog = true) }

            ArgoApplicationDetailUiAction.DismissSyncDialog ->
                _uiState.update { it.copy(showSyncDialog = false) }

            ArgoApplicationDetailUiAction.ConfirmSync -> {
                _uiState.update { it.copy(showSyncDialog = false) }
                mutate(successMessage = "Syncing \"$name\"") { clusterId ->
                    syncApplication(clusterId, namespace, name)
                }
            }
        }
    }

    private fun mutate(
        successMessage: String,
        call: suspend (clusterId: String?) -> Result<Unit>,
    ) {
        if (_uiState.value.isMutating) return
        _uiState.update { it.copy(isMutating = true) }
        viewModelScope.launch {
            val result = call(activeCluster.id())
            _uiState.update { it.copy(isMutating = false) }
            val message = result.exceptionOrNull()?.message ?: successMessage
            _effects.send(ArgoApplicationDetailUiEffect.ShowMessage(message))
            if (result.isSuccess) application.load()
        }
    }
}
