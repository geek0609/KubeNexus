package dev.hridaya.kubenexus.presentation.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.domain.model.Cluster
import dev.hridaya.kubenexus.domain.model.ClusterConnectionStatus
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.usecase.CheckClusterHealthUseCase
import dev.hridaya.kubenexus.domain.usecase.ClearCachedDataUseCase
import dev.hridaya.kubenexus.domain.usecase.DeleteClusterUseCase
import dev.hridaya.kubenexus.domain.usecase.GetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.usecase.GetClusterInfoUseCase
import dev.hridaya.kubenexus.domain.usecase.GetClustersUseCase
import dev.hridaya.kubenexus.domain.usecase.GetNamespacesUseCase
import dev.hridaya.kubenexus.domain.usecase.ObserveLastSyncedUseCase
import dev.hridaya.kubenexus.domain.usecase.RefreshWorkloadsUseCase
import dev.hridaya.kubenexus.domain.usecase.SetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.usecase.TestClusterConnectionUseCase
import dev.hridaya.kubenexus.domain.usecase.UpdateClusterNameUseCase
import dev.hridaya.kubenexus.presentation.common.namespaceFilterOptions
import dev.hridaya.kubenexus.presentation.common.toConnectionStatus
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
    private val getClustersUseCase: GetClustersUseCase,
    private val getActiveClusterUseCase: GetActiveClusterUseCase,
    private val getNamespacesUseCase: GetNamespacesUseCase,
    private val observeLastSynced: ObserveLastSyncedUseCase,
    private val refreshWorkloadsUseCase: RefreshWorkloadsUseCase,
    private val setActiveClusterUseCase: SetActiveClusterUseCase,
    private val deleteClusterUseCase: DeleteClusterUseCase,
    private val clearCachedDataUseCase: ClearCachedDataUseCase,
    private val updateClusterNameUseCase: UpdateClusterNameUseCase,
    private val testClusterConnectionUseCase: TestClusterConnectionUseCase,
    private val checkClusterHealthUseCase: CheckClusterHealthUseCase,
    private val getClusterInfoUseCase: GetClusterInfoUseCase,
    private val networkMonitor: NetworkMonitor,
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

    private var lastSyncedClusterId: String? = null

    // At most one refresh and one health check run at a time. A newer one cancels the
    // older, and results are applied only while their cluster is still the active one, so a
    // slow answer from the previous cluster cannot overwrite the new cluster's state.
    private var refreshJob: Job? = null
    private var healthJob: Job? = null
    private var infoJob: Job? = null
    private var usageClusterId: String? = null

    private fun isActiveCluster(clusterId: String) = _uiState.value.activeCluster?.id == clusterId

    private val _effects = Channel<HomeUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        observeNetworkConnectivity()
        observeLocalDatabase()
        observeUsage()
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
                    if (clusterId != usageClusterId) setUsage(clusterId, emptyList())
                    when (status) {
                        ClusterConnectionStatus.CONNECTED -> if (clusterId != null) loadUsage(
                            clusterId
                        )

                        ClusterConnectionStatus.CONNECTING -> Unit
                        else -> setUsage(clusterId, emptyList())
                    }
                }
        }
    }

    private suspend fun loadUsage(clusterId: String) {
        val info = getClusterInfoUseCase(clusterId).getOrNull()?.takeIf { it.metricsAvailable }
        setUsage(clusterId, info?.usageStats().orEmpty())
    }

    private fun setUsage(clusterId: String?, usage: List<UsageStat>) {
        usageClusterId = clusterId
        _uiState.update { it.copy(usage = usage) }
    }

    private fun observeNetworkConnectivity() {
        viewModelScope.launch(dispatcherProvider.main) {
            networkMonitor.isOnline.collect { online ->
                val wasOffline = !_uiState.value.isOnline
                _uiState.update { it.copy(isOnline = online) }
                val clusterId = _uiState.value.activeCluster?.id
                if (!online) {
                    _uiState.update {
                        if (it.activeCluster != null) {
                            it.copy(clusterConnectionStatus = ClusterConnectionStatus.DISCONNECTED)
                        } else {
                            it.copy(clusterConnectionStatus = ClusterConnectionStatus.OFFLINE)
                        }
                    }
                } else if (wasOffline && clusterId != null) {
                    checkActiveClusterHealth(clusterId)
                }
            }
        }
    }

    private fun observeLocalDatabase() {
        viewModelScope.launch(dispatcherProvider.main) {
            combine(
                getClustersUseCase(),
                getActiveClusterUseCase(),
                ::Pair,
            ).flatMapLatest { (clusters, activeCluster) ->
                val clusterId = activeCluster?.id
                combine(
                    getNamespacesUseCase(clusterId),
                    observeLastSynced(clusterId, ResourceKinds.Pods),
                ) { namespaces, lastRefreshed ->
                    LocalWorkloadData(
                        clusters = clusters,
                        activeCluster = activeCluster,
                        namespaces = namespaces,
                        lastRefreshed = lastRefreshed,
                    )
                }.catch { t ->
                    Log.w(TAG, LogSanitizer.withStackTrace("Could not load workloads", t))
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            clusterConnectionStatus = ClusterConnectionStatus.DISCONNECTED,
                        )
                    }
                }
            }.catch { t ->
                // The cluster list itself failed (e.g. the database). Keep the app usable.
                Log.w(TAG, LogSanitizer.withStackTrace("Could not load clusters", t))
                _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
            }.collect { data ->
                val status = when {
                    data.activeCluster == null -> ClusterConnectionStatus.OFFLINE
                    refreshJob?.isActive == true || _uiState.value.isConnecting -> ClusterConnectionStatus.CONNECTING
                    _uiState.value.clusterConnectionStatus == ClusterConnectionStatus.DISCONNECTED -> ClusterConnectionStatus.DISCONNECTED
                    else -> ClusterConnectionStatus.CONNECTED
                }

                val switchedCluster = data.activeCluster != null &&
                        lastSyncedClusterId != null &&
                        lastSyncedClusterId != data.activeCluster.id

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        clusters = data.clusters,
                        activeCluster = data.activeCluster,
                        // The last cluster's numbers must not show on this one.
                        usage = if (switchedCluster) emptyList() else state.usage,
                        availableNamespaces = if (data.namespaces.isNotEmpty() || switchedCluster) {
                            namespaceFilterOptions(data.namespaces)
                        } else {
                            state.availableNamespaces
                        },
                        lastRefreshedAt = data.lastRefreshed ?: state.lastRefreshedAt,
                        clusterConnectionStatus = status,
                    )
                }

                if (data.activeCluster != null && lastSyncedClusterId != data.activeCluster.id) {
                    lastSyncedClusterId = data.activeCluster.id
                    checkActiveClusterHealth(data.activeCluster.id)
                    if (data.lastRefreshed == null) {
                        performRefresh(data.activeCluster.id, showIndicator = false)
                    }
                }
            }
        }
    }

    private fun checkActiveClusterHealth(clusterId: String) {
        if (!_uiState.value.isOnline) {
            _uiState.update { it.copy(clusterConnectionStatus = ClusterConnectionStatus.DISCONNECTED) }
            return
        }
        healthJob?.cancel()
        healthJob = viewModelScope.launch(dispatcherProvider.io) {
            val result = checkClusterHealthUseCase.checkHealth(clusterId)
            if (!isActiveCluster(clusterId)) return@launch
            _uiState.update { it.copy(clusterConnectionStatus = result.toConnectionStatus()) }
        }
    }

    private fun showClusterInfo(cluster: Cluster) {
        _uiState.update { it.copy(clusterInfo = ClusterInfoUiState(cluster)) }
        infoJob?.cancel()
        infoJob = viewModelScope.launch(dispatcherProvider.io) {
            val result = getClusterInfoUseCase(cluster.id)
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

    private data class LocalWorkloadData(
        val clusters: List<Cluster>,
        val activeCluster: Cluster?,
        val namespaces: List<String>,
        val lastRefreshed: Long?,
    )

    fun onAction(action: HomeUiAction) {
        when (action) {
            is HomeUiAction.RefreshWorkloads -> {
                // A health check still waiting to time out would overwrite this refresh's result.
                healthJob?.cancel()
                performRefresh(_uiState.value.activeCluster?.id)
            }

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
    private fun performRefresh(clusterId: String?, showIndicator: Boolean = true) {
        if (clusterId == null) return

        _uiState.update {
            it.copy(
                isRefreshing = showIndicator,
                clusterConnectionStatus = ClusterConnectionStatus.CONNECTING,
            )
        }

        refreshJob?.cancel()
        refreshJob = viewModelScope.launch(dispatcherProvider.main) {
            val result = refreshWorkloadsUseCase(clusterId)
            if (!isActiveCluster(clusterId)) return@launch
            when (result) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            clusterConnectionStatus = ClusterConnectionStatus.CONNECTED,
                        )
                    }
                }

                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            clusterConnectionStatus = ClusterConnectionStatus.DISCONNECTED,
                        )
                    }
                    _effects.send(HomeUiEffect.ShowMessage("Couldn't refresh the cluster. Check that it is reachable."))
                }
            }
        }
    }

    private fun selectActiveCluster(clusterId: String) {
        _uiState.update {
            it.copy(
                isConnecting = true,
                clusterConnectionStatus = ClusterConnectionStatus.CONNECTING,
            )
        }

        viewModelScope.launch(dispatcherProvider.main) {
            when (val result = setActiveClusterUseCase(clusterId)) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(
                            isConnecting = false,
                            clusterConnectionStatus = ClusterConnectionStatus.CONNECTED,
                        )
                    }
                }

                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            isConnecting = false,
                            errorDialogData = ErrorDialogData(
                                title = "Failed to Activate Cluster",
                                errorMessage = "Could not establish connection to the selected cluster.",
                                rawErrorTrace = result.error.message,
                            ),
                        )
                    }
                    // The switch failed, so the cluster that was active still is.
                    val activeId = _uiState.value.activeCluster?.id
                    if (activeId != null) {
                        checkActiveClusterHealth(activeId)
                    } else {
                        _uiState.update {
                            it.copy(clusterConnectionStatus = ClusterConnectionStatus.OFFLINE)
                        }
                    }
                }
            }
        }
    }

    private fun testClusterConnection(clusterId: String) {
        _uiState.update {
            it.copy(
                clusterTestStatuses = it.clusterTestStatuses + (clusterId to ClusterTestStatus.TESTING),
            )
        }

        viewModelScope.launch(dispatcherProvider.main) {
            when (val result = testClusterConnectionUseCase.testCluster(clusterId)) {
                is Result.Success -> _uiState.update {
                    it.copy(
                        clusterTestStatuses = it.clusterTestStatuses + (clusterId to ClusterTestStatus.HEALTHY),
                        clusterConnectionStatus = if (it.activeCluster?.id == clusterId) ClusterConnectionStatus.CONNECTED else it.clusterConnectionStatus,
                    )
                }

                is Result.Error -> _uiState.update {
                    it.copy(
                        clusterTestStatuses = it.clusterTestStatuses + (clusterId to ClusterTestStatus.UNHEALTHY),
                        clusterConnectionStatus = if (it.activeCluster?.id == clusterId) ClusterConnectionStatus.DISCONNECTED else it.clusterConnectionStatus,
                        errorDialogData = ErrorDialogData(
                            title = "Connection Check Failed",
                            errorMessage = "Failed to connect to cluster.",
                            rawErrorTrace = result.error.message,
                        ),
                    )
                }
            }
            delay(TEST_RESULT_VISIBLE_MS)
            _uiState.update { it.copy(clusterTestStatuses = it.clusterTestStatuses - clusterId) }
        }
    }

    private fun saveClusterName(clusterId: String, newName: String) {
        viewModelScope.launch(dispatcherProvider.main) {
            when (val result = updateClusterNameUseCase(clusterId, newName)) {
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
            when (val result = deleteClusterUseCase(clusterId)) {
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
            when (clearCachedDataUseCase()) {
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
    }
}
