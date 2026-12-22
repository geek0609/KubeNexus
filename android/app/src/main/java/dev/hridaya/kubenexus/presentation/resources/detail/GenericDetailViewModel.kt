package dev.hridaya.kubenexus.presentation.resources.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectSummary
import dev.hridaya.kubenexus.domain.model.resource.ResourceKind
import dev.hridaya.kubenexus.domain.model.resource.podIntermediates
import dev.hridaya.kubenexus.domain.usecase.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.ExplainResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.GetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.usecase.GetEventsUseCase
import dev.hridaya.kubenexus.domain.usecase.GetRelatedPodsUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The detail screen of any kind declared with `ResourceKinds.generic`.
 *
 * Nothing is cached or kept across process death: the describe result may hold a Secret's
 * values, so it lives only in this view model's state.
 */
@HiltViewModel(assistedFactory = GenericDetailViewModel.Factory::class)
class GenericDetailViewModel @AssistedInject constructor(
    @Assisted private val kind: ResourceKind<GenericObjectSummary, GenericObjectDetails>,
    @Assisted("namespace") private val namespace: String,
    @Assisted("name") private val name: String,
    private val getActiveClusterUseCase: GetActiveClusterUseCase,
    private val describeResource: DescribeResourceUseCase,
    private val explainResource: ExplainResourceUseCase,
    private val getEvents: GetEventsUseCase,
    private val getRelatedPods: GetRelatedPodsUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            kind: ResourceKind<GenericObjectSummary, GenericObjectDetails>,
            @Assisted("namespace") namespace: String,
            @Assisted("name") name: String,
        ): GenericDetailViewModel
    }

    private val _uiState =
        MutableStateFlow(
            GenericDetailUiState(
                name = name,
                namespace = namespace,
                offersPods = kind.type.podIntermediates != null,
            ),
        )
    val uiState: StateFlow<GenericDetailUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var eventsJob: Job? = null
    private var podsJob: Job? = null
    private var schemaChecked = false

    fun onAction(action: GenericDetailUiAction) {
        when (action) {
            GenericDetailUiAction.Refresh -> {
                load()
                loadEvents()
                if (podsJob != null) loadPods()
            }

            GenericDetailUiAction.LoadEvents -> loadEvents()
            GenericDetailUiAction.LoadPods -> if (_uiState.value.pods !is Result.Success) loadPods()
        }
    }

    private fun loadEvents() {
        eventsJob?.cancel()
        eventsJob = viewModelScope.launch(dispatcherProvider.main) {
            val result = getEvents(activeClusterId(), kind.type, namespace, name)
            _uiState.update { it.copy(events = result) }
        }
    }

    private fun loadPods() {
        podsJob?.cancel()
        podsJob = viewModelScope.launch(dispatcherProvider.main) {
            val result = getRelatedPods(activeClusterId(), kind.type, namespace, name)
            _uiState.update { it.copy(pods = result) }
        }
    }

    private suspend fun activeClusterId() = getActiveClusterUseCase().firstOrNull()?.id

    private fun load() {
        _uiState.update {
            it.copy(
                isRefreshing = it.details != null,
                isLoading = it.details == null,
                errorMessage = null
            )
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch(dispatcherProvider.main) {
            val clusterId = getActiveClusterUseCase().firstOrNull()?.id
            when (val result = describeResource(clusterId, kind, namespace, name)) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            details = result.data,
                            errorMessage = null,
                            staleNotice = null,
                        )
                    }
                    chooseEditor(clusterId, result.data.sensitive)
                }

                is Result.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = if (it.details == null) result.error.message else null,
                        staleNotice = if (it.details != null) STALE_REFRESH_NOTICE else null,
                    )
                }
            }
        }
    }

    /**
     * A kind whose schema has a `data` map is edited as entries; any other as JSON. Secrets are
     * only ever edited as entries, so one without a schema has no editor.
     */
    private fun chooseEditor(clusterId: String?, sensitive: Boolean) {
        if (schemaChecked) return
        schemaChecked = true
        viewModelScope.launch(dispatcherProvider.main) {
            val result = explainResource(clusterId, kind.type.kind, kind.type.apiVersion)
            val hasData = result is Result.Success &&
                    result.data.fields.any { it.name == "data" && it.type.startsWith("object") }
            val mode = when {
                hasData -> EditMode.DataEntries
                sensitive -> null
                else -> EditMode.Manifest
            }
            _uiState.update { it.copy(editMode = mode) }
        }
    }

    internal companion object {
        const val STALE_REFRESH_NOTICE = "Couldn't refresh. Showing the last known state."
    }
}
