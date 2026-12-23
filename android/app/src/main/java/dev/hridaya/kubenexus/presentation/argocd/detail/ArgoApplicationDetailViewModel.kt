package dev.hridaya.kubenexus.presentation.argocd.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.resources.detail.DetailLoaders
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Detail screen for one Argo CD Application. */
@HiltViewModel(assistedFactory = ArgoApplicationDetailViewModel.Factory::class)
class ArgoApplicationDetailViewModel @AssistedInject constructor(
    @Assisted("namespace") namespace: String,
    @Assisted("name") name: String,
    detailLoaders: DetailLoaders,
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

    init {
        viewModelScope.launch(dispatcherProvider.main) {
            application.state.collect { detail -> _uiState.update { it.copy(detail = detail) } }
        }
    }

    fun onAction(action: ArgoApplicationDetailUiAction) {
        when (action) {
            ArgoApplicationDetailUiAction.Reload -> application.load()
            ArgoApplicationDetailUiAction.LoadEvents -> application.loadEvents()
        }
    }
}
