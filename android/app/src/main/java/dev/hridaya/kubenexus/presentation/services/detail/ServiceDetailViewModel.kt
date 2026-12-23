package dev.hridaya.kubenexus.presentation.services.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.usecase.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.GetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.usecase.GetEventsUseCase
import dev.hridaya.kubenexus.domain.usecase.GetRelatedPodsUseCase
import dev.hridaya.kubenexus.presentation.common.onReconnected
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Detail screen for one Service: fetches its live describe details, and re-fetches
 * automatically when network connectivity is restored.
 */
@HiltViewModel(assistedFactory = ServiceDetailViewModel.Factory::class)
class ServiceDetailViewModel @AssistedInject constructor(
    @Assisted("serviceName") val serviceName: String,
    @Assisted("namespace") val namespace: String,
    private val getActiveClusterUseCase: GetActiveClusterUseCase,
    private val describeResource: DescribeResourceUseCase,
    private val getRelatedPods: GetRelatedPodsUseCase,
    private val getEvents: GetEventsUseCase,
    private val networkMonitor: NetworkMonitor,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("serviceName") serviceName: String,
            @Assisted("namespace") namespace: String,
        ): ServiceDetailViewModel
    }

    private val _uiState = MutableStateFlow(
        ServiceDetailUiState(
            serviceName = serviceName,
            namespace = namespace,
        ),
    )
    val uiState: StateFlow<ServiceDetailUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var podsJob: Job? = null
    private var eventsJob: Job? = null

    init {
        observeNetwork()
        load()
    }

    private fun observeNetwork() {
        viewModelScope.launch(dispatcherProvider.main) { networkMonitor.onReconnected(::load) }
    }

    fun onAction(action: ServiceDetailUiAction) {
        when (action) {
            ServiceDetailUiAction.Refresh -> {
                load()
                if (podsJob != null) loadPods()
            }

            ServiceDetailUiAction.LoadPods -> if (_uiState.value.pods !is Result.Success) loadPods()
            ServiceDetailUiAction.LoadEvents -> loadEvents()
            is ServiceDetailUiAction.ShowPortForwardDialog -> _uiState.update {
                it.copy(showPortForwardDialog = action.show)
            }
        }
    }

    private fun loadEvents() {
        eventsJob?.cancel()
        eventsJob = viewModelScope.launch(dispatcherProvider.main) {
            val clusterId = getActiveClusterUseCase().firstOrNull()?.id
            val result = getEvents(clusterId, ResourceKinds.Services.type, namespace, serviceName)
            _uiState.update { it.copy(events = result) }
        }
    }

    private fun loadPods() {
        podsJob?.cancel()
        podsJob = viewModelScope.launch(dispatcherProvider.main) {
            val clusterId = getActiveClusterUseCase().firstOrNull()?.id
            val result =
                getRelatedPods(clusterId, ResourceKinds.Services.type, namespace, serviceName)
            _uiState.update { it.copy(pods = result) }
        }
    }

    /** Pulls fresh describe details over the network. */
    private fun load() {
        loadEvents()
        val isExplicitRefresh = _uiState.value.service != null
        _uiState.update { state ->
            state.copy(
                isRefreshing = isExplicitRefresh,
                isLoading = !isExplicitRefresh && state.isLoading,
                errorMessage = null,
            )
        }
        val dispatcher = dispatcherProvider.main
        loadJob?.cancel()
        loadJob = viewModelScope.launch(dispatcher) {
            val clusterId = getActiveClusterUseCase().firstOrNull()?.id

            when (val result =
                describeResource(clusterId, ResourceKinds.Services, namespace, serviceName)) {
                is Result.Success -> _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        service = result.data,
                        errorMessage = null,
                        staleNotice = null,
                    )
                }

                is Result.Error -> _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = if (state.service == null) LOAD_ERROR_MESSAGE else null,
                        staleNotice = if (state.service == null) null else STALE_REFRESH_NOTICE,
                    )
                }
            }
        }
    }

    internal companion object {
        const val LOAD_ERROR_MESSAGE =
            "Couldn't load this service. Check that the cluster is reachable."
        const val STALE_REFRESH_NOTICE = "Couldn't refresh. Showing the last known state."
    }
}
