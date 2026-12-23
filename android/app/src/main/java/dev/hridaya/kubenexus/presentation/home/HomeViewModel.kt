package dev.hridaya.kubenexus.presentation.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.onError
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.model.Cluster
import dev.hridaya.kubenexus.domain.model.ClusterConnectionStatus
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.repository.ClusterRepository
import dev.hridaya.kubenexus.domain.repository.NamespaceRepository
import dev.hridaya.kubenexus.domain.repository.ResourceRepository
import dev.hridaya.kubenexus.presentation.common.namespaceFilterOptions
import dev.hridaya.kubenexus.presentation.resources.CustomResourceCatalog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val activeCluster: ActiveCluster,
    private val clusterRepository: ClusterRepository,
    private val namespaceRepository: NamespaceRepository,
    private val resourceRepository: ResourceRepository,
    customResourceCatalog: CustomResourceCatalog,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    /** Only the active cluster's id, for screens that need to follow cluster switches. */
    val activeClusterId: StateFlow<String?> = _uiState
        .map { it.activeCluster?.id }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val clustersLoaded: StateFlow<Boolean> = _uiState
        .map { !it.isLoading }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val customResources = customResourceCatalog.presentations

    private var refreshJob: Job? = null
    private var infoJob: Job? = null

    private val _effects = Channel<HomeUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        observeClusters()
        observeNamespaces()
        observeLastRefresh()
        observeUsage()
    }

    private fun observeClusters() {
        viewModelScope.launch(dispatcherProvider.main) {
            combine(
                clusterRepository.getClustersStream(),
                activeCluster.state.filter { it.isLoaded },
                ::Pair,
            ).catch { t ->
                // The cluster list itself failed (e.g. the database). Keep the app usable.
                Log.w(TAG, LogSanitizer.withStackTrace("Could not load clusters", t))
                _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
            }.collect { (clusters, active) ->
                _uiState.update {
                    val state = if (it.activeCluster?.id == active.cluster?.id) {
                        it
                    } else {
                        it.copy(isRefreshing = false, lastRefreshedAt = null, usage = emptyList())
                    }
                    state.copy(
                        isLoading = false,
                        clusters = clusters,
                        activeCluster = active.cluster,
                        clusterConnectionStatus = active.status,
                    )
                }
            }
        }
    }

    private fun observeNamespaces() {
        viewModelScope.launch(dispatcherProvider.main) {
            activeClusterId.flatMapLatest(namespaceRepository::observeNames).collect { names ->
                _uiState.update { it.copy(availableNamespaces = namespaceFilterOptions(names)) }
            }
        }
    }

    /** Follows when the active cluster's pods were last read, and reads them the first time. */
    private fun observeLastRefresh() {
        viewModelScope.launch(dispatcherProvider.main) {
            activeClusterId.collectLatest { clusterId ->
                if (clusterId == null) return@collectLatest
                val lastRefresh =
                    resourceRepository.observeLastSynced(clusterId, ResourceKinds.Pods).catch { t ->
                        Log.w(TAG, LogSanitizer.withStackTrace("Could not load workloads", t))
                    }
                if (lastRefresh.firstOrNull() == null) refresh(showIndicator = false)
                lastRefresh.filterNotNull().collect { time ->
                    updateWhileActive(clusterId) { it.copy(lastRefreshedAt = time) }
                }
            }
        }
    }

    /**
     * Reads the active cluster's usage each time it becomes connected: when the app opens, after
     * every refresh and when it comes back. The last numbers stay up while it is only refreshing.
     */
    private fun observeUsage() {
        viewModelScope.launch(dispatcherProvider.main) {
            _uiState
                .map { it.activeCluster?.id to it.clusterConnectionStatus }
                .distinctUntilChanged()
                .collectLatest { (clusterId, status) ->
                    when (status) {
                        ClusterConnectionStatus.CONNECTED -> if (clusterId != null) loadUsage(clusterId)
                        ClusterConnectionStatus.CONNECTING -> Unit
                        else -> _uiState.update { it.copy(usage = emptyList()) }
                    }
                }
        }
    }

    private suspend fun loadUsage(clusterId: String) {
        val info = clusterRepository.getClusterInfo(clusterId).getOrNull()?.takeIf { it.metricsAvailable }
        updateWhileActive(clusterId) { it.copy(usage = info?.usageStats().orEmpty()) }
    }

    /** What was read from [clusterId] must not show once another cluster is active. */
    private fun updateWhileActive(clusterId: String, change: (HomeUiState) -> HomeUiState) =
        _uiState.update { if (it.activeCluster?.id == clusterId) change(it) else it }

    private fun showClusterInfo(cluster: Cluster) {
        _uiState.update { it.copy(clusterInfo = ClusterInfoUiState(cluster)) }
        infoJob?.cancel()
        infoJob = viewModelScope.launch(dispatcherProvider.io) {
            val result = clusterRepository.getClusterInfo(cluster.id)
            _uiState.update {
                if (it.clusterInfo == null) return@update it
                it.copy(
                    clusterInfo = when (result) {
                        is Result.Success -> ClusterInfoUiState(cluster, false, info = result.data)
                        is Result.Error ->
                            ClusterInfoUiState(cluster, false, error = result.error.message)
                    },
                )
            }
        }
    }

    fun onAction(action: HomeUiAction) {
        when (action) {
            is HomeUiAction.RefreshWorkloads -> refresh()

            is HomeUiAction.OpenFabMenu -> {
                _uiState.update { it.copy(showFabMenu = true) }
            }

            is HomeUiAction.DismissFabMenu -> {
                _uiState.update { it.copy(showFabMenu = false) }
            }

            is HomeUiAction.SelectClusterClicked -> {
                selectActiveCluster(action.clusterId)
            }

            is HomeUiAction.TestClusterConnectionClicked -> {
                testClusterConnection(action.clusterId)
            }

            is HomeUiAction.RequestEditCluster -> {
                _uiState.update { it.copy(editingCluster = action.cluster) }
            }

            is HomeUiAction.DismissEditCluster -> {
                _uiState.update { it.copy(editingCluster = null) }
            }

            is HomeUiAction.SaveClusterName -> {
                saveClusterName(action.clusterId, action.newName)
            }

            is HomeUiAction.RequestDeleteCluster -> {
                _uiState.update { it.copy(clusterToDelete = action.cluster) }
            }

            is HomeUiAction.DismissDeleteCluster -> {
                _uiState.update { it.copy(clusterToDelete = null) }
            }

            is HomeUiAction.ConfirmDeleteCluster -> {
                _uiState.update { it.copy(clusterToDelete = null) }
                deleteCluster(action.clusterId)
            }

            is HomeUiAction.ShowClusterInfo -> showClusterInfo(action.cluster)

            is HomeUiAction.DismissClusterInfo -> {
                infoJob?.cancel()
                _uiState.update { it.copy(clusterInfo = null) }
            }

            is HomeUiAction.ClearCachedData -> clearCachedData()

            is HomeUiAction.DismissErrorDialog -> {
                _uiState.update { it.copy(errorDialogData = null) }
            }
        }
    }

    /**
     * Fetches the cluster's workloads. A first load passes [showIndicator] false, as the cluster
     * card already says it is connecting.
     */
    private fun refresh(showIndicator: Boolean = true) {
        val clusterId = _uiState.value.activeCluster?.id ?: return
        _uiState.update { it.copy(isRefreshing = showIndicator) }
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch(dispatcherProvider.main) {
            val result = activeCluster.refresh()
            if (_uiState.value.activeCluster?.id != clusterId) return@launch
            _uiState.update { it.copy(isRefreshing = false) }
            result.onError { error ->
                val message = if (error is AppError.Forbidden) error.message else UNREACHABLE_MESSAGE
                _effects.send(HomeUiEffect.ShowMessage(message))
            }
        }
    }

    private fun selectActiveCluster(clusterId: String) {
        viewModelScope.launch(dispatcherProvider.main) {
            activeCluster.switchTo(clusterId).onError { error ->
                _uiState.update {
                    it.copy(
                        errorDialogData = ErrorDialogData(
                            title = "Failed to Activate Cluster",
                            errorMessage = "Could not establish connection to the selected cluster.",
                            rawErrorTrace = error.message,
                        ),
                    )
                }
            }
        }
    }

    private fun testClusterConnection(clusterId: String) {
        fun show(status: ClusterTestStatus) = _uiState.update {
            it.copy(clusterTestStatuses = it.clusterTestStatuses + (clusterId to status))
        }

        show(ClusterTestStatus.TESTING)
        viewModelScope.launch(dispatcherProvider.main) {
            when (val result = activeCluster.test(clusterId)) {
                is Result.Success -> show(ClusterTestStatus.HEALTHY)
                is Result.Error -> {
                    show(ClusterTestStatus.UNHEALTHY)
                    _uiState.update {
                        it.copy(
                            errorDialogData = ErrorDialogData(
                                title = "Connection Check Failed",
                                errorMessage = "Failed to connect to cluster.",
                                rawErrorTrace = result.error.message,
                            ),
                        )
                    }
                }
            }
            delay(TEST_RESULT_VISIBLE_MS)
            _uiState.update { it.copy(clusterTestStatuses = it.clusterTestStatuses - clusterId) }
        }
    }

    private fun saveClusterName(clusterId: String, newName: String) {
        viewModelScope.launch(dispatcherProvider.main) {
            when (val result = clusterRepository.updateClusterName(clusterId, newName)) {
                is Result.Success -> {
                    _uiState.update { it.copy(editingCluster = null) }
                }

                is Result.Error -> {
                    _effects.send(HomeUiEffect.ShowMessage("Couldn't rename the cluster."))
                }
            }
        }
    }

    private fun deleteCluster(clusterId: String) {
        viewModelScope.launch(dispatcherProvider.main) {
            when (val result = clusterRepository.deleteCluster(clusterId)) {
                is Result.Success -> {
                    _effects.send(HomeUiEffect.ShowMessage("Cluster removed"))
                }

                is Result.Error -> {
                    _effects.send(HomeUiEffect.ShowMessage("Couldn't remove the cluster. Check your connection."))
                }
            }
        }
    }

    private fun clearCachedData() {
        viewModelScope.launch(dispatcherProvider.main) {
            when (clusterRepository.clearCachedData()) {
                is Result.Success -> _effects.send(
                    HomeUiEffect.ShowMessage("Cached cluster data cleared"),
                )

                is Result.Error -> _effects.send(
                    HomeUiEffect.ShowMessage("Couldn't clear cached data."),
                )
            }
        }
    }

    private companion object {
        const val TAG = "$APP_LOG_TAG_PREFIX/HomeViewModel"
        const val TEST_RESULT_VISIBLE_MS = 2500L
        const val UNREACHABLE_MESSAGE = "Couldn't refresh the cluster. Check that it is reachable."
    }
}
