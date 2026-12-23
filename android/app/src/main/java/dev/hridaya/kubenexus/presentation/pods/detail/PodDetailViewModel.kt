package dev.hridaya.kubenexus.presentation.pods.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.model.ContainerRef
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.repository.PodRepository
import dev.hridaya.kubenexus.domain.repository.ResourceRepository
import dev.hridaya.kubenexus.domain.usecase.DeleteResourceUseCase
import dev.hridaya.kubenexus.presentation.logs.LogReader
import dev.hridaya.kubenexus.presentation.logs.LogSource
import dev.hridaya.kubenexus.presentation.pods.components.terminal.GhosttyTerminalEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val METRICS_POLL_INTERVAL_MS = 5_000L

/**
 * Backoff ceiling for a metrics endpoint that keeps failing. metrics-server is
 * optional, so a cluster without it returns 404 on every poll; retrying at the
 * normal cadence forever would waste battery and data for no possible benefit.
 */
private const val METRICS_MAX_BACKOFF_MS = 160_000L

@HiltViewModel(assistedFactory = PodDetailViewModel.Factory::class)
class PodDetailViewModel @AssistedInject constructor(
    @Assisted("podName") private val podName: String,
    @Assisted("namespace") private val namespace: String,
    private val activeCluster: ActiveCluster,
    private val resourceRepository: ResourceRepository,
    private val podRepository: PodRepository,
    private val deleteResource: DeleteResourceUseCase,
    logReaders: LogReader.Factory,
    private val networkMonitor: NetworkMonitor,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("podName") podName: String,
            @Assisted("namespace") namespace: String,
        ): PodDetailViewModel
    }

    val terminalEngine = GhosttyTerminalEngine()

    private val _uiState = MutableStateFlow(
        PodDetailUiState(
            podName = podName,
            namespace = namespace,
        ),
    )
    val uiState: StateFlow<PodDetailUiState> = _uiState.asStateFlow()

    private val _effects = Channel<PodDetailUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val activeClusterId get() = activeCluster.state.value.cluster?.id
    private var describeJob: Job? = null
    private var metricsJob: Job? = null

    /** The selected container's logs. */
    val logs = logReaders.create(viewModelScope) {
        // Logs opened from the list are asked for before the pod's containers are known.
        val ready = _uiState.first { it.selectedContainer != null || !it.isLoading }
        Result.Success(listOf(LogSource(ContainerRef(namespace, podName, ready.selectedContainer))))
    }

    private val terminal = PodTerminalController(
        scope = viewModelScope,
        dispatcherProvider = dispatcherProvider,
        engine = terminalEngine,
        podRepository = podRepository,
        state = _uiState,
        namespace = namespace,
        podName = podName,
    )

    init {
        terminalEngine.initialize()
        observeNetwork()
        observeClusterStatus()
        fetchDescribe()
    }

    /**
     * Starts sampling pod usage into a rolling buffer covering the widest
     * selectable range. Poll cadence is fixed; the dropdown only changes how much
     * history the chart shows.
     *
     * Driven by the screen's lifecycle rather than started in `init`, because a
     * ViewModel outlives the UI being visible: polling from `init` continued
     * while the app sat in the background.
     */
    fun startMetricsPolling() {
        if (metricsJob?.isActive == true) return
        metricsJob = viewModelScope.launch(dispatcherProvider.io) {
            var backoffMs = METRICS_POLL_INTERVAL_MS
            while (isActive) {
                val shouldPoll = _uiState.value.isOnline && _uiState.value.podDetails != null
                if (shouldPoll) {
                    backoffMs = if (fetchMetricsSample()) {
                        METRICS_POLL_INTERVAL_MS
                    } else {
                        (backoffMs * 2).coerceAtMost(METRICS_MAX_BACKOFF_MS)
                    }
                }
                delay(if (shouldPoll) backoffMs else METRICS_POLL_INTERVAL_MS)
            }
        }
    }

    /** Suspends sampling while the screen is not visible. */
    fun stopMetricsPolling() {
        metricsJob?.cancel()
        metricsJob = null
    }

    /** Returns true when the endpoint responded, regardless of whether it had a sample. */
    private suspend fun fetchMetricsSample(): Boolean {
        val clusterId = activeClusterId ?: return false
        return when (val result = podRepository.getSinglePodMetrics(clusterId, namespace, podName)) {
            is Result.Success -> {
                result.data?.let { sample ->
                    _uiState.update { state ->
                        // metrics-server refreshes every ~15 s, so most polls return the sample
                        // already held. The window is measured in server time, from the newest
                        // sample, so a device clock that disagrees with the cluster's cannot
                        // empty the chart.
                        val samples = (state.metricsSamples + sample)
                            .distinctBy { it.timestampMillis }
                            .sortedBy { it.timestampMillis }
                        val cutoff =
                            samples.last().timestampMillis - MetricsRange.MINUTES_5.durationMs
                        state.copy(metricsSamples = samples.filter { it.timestampMillis >= cutoff })
                    }
                }
                _uiState.update { it.copy(isLoadingMetrics = false) }
                true
            }

            is Result.Error -> {
                _uiState.update { it.copy(isLoadingMetrics = false) }
                false
            }
        }
    }

    private fun observeNetwork() {
        viewModelScope.launch(dispatcherProvider.main) {
            networkMonitor.isOnline.collect { online ->
                val wasOffline = !_uiState.value.isOnline
                _uiState.update { it.copy(isOnline = online) }
                if (online && wasOffline) fetchDescribe()
                if (!online && _uiState.value.isTerminalActive) {
                    terminal.stop(notice = "Network disconnected - terminal session closed")
                }
            }
        }
    }

    private fun observeClusterStatus() {
        activeCluster.recheck()
        viewModelScope.launch(dispatcherProvider.main) {
            activeCluster.state.collect { active ->
                _uiState.update { it.copy(isConnected = active.isReachable) }
            }
        }
    }

    fun onAction(action: PodDetailUiAction) {
        when (action) {
            is PodDetailUiAction.SelectMetricsRange -> {
                _uiState.update { it.copy(metricsRange = action.range) }
            }

            is PodDetailUiAction.RefreshDescribe -> fetchDescribe(isRefresh = true)

            is PodDetailUiAction.SelectTab -> {
                _uiState.update { it.copy(selectedTab = action.tab) }
                openLogsIfSelected()
            }

            is PodDetailUiAction.SelectContainer -> {
                if (_uiState.value.selectedContainer == action.containerName) return
                _uiState.update { it.copy(selectedContainer = action.containerName) }
                // A shell stays attached to the container it was opened in; switching the
                // selected container ends it rather than silently typing into the old one.
                if (_uiState.value.isTerminalActive) {
                    terminal.stop(notice = "Switched to container '${action.containerName}'. Start a shell to attach.")
                }
                logs.sourcesChanged()
                openLogsIfSelected()
            }

            is PodDetailUiAction.StartInteractiveTerminal -> {
                terminal.start(activeClusterId, action.shell)
            }

            is PodDetailUiAction.StopInteractiveTerminal -> {
                terminal.stop()
            }

            is PodDetailUiAction.ClearTerminal -> {
                // Keeps the current grid size; the canvas only re-sends it when it changes.
                terminalEngine.initialize()
            }

            is PodDetailUiAction.ShowDeleteDialog -> {
                _uiState.update { it.copy(showDeleteConfirmDialog = action.show) }
            }

            is PodDetailUiAction.ConfirmDeletePod -> {
                deletePod()
            }
        }
    }

    private fun fetchDescribe(isRefresh: Boolean = false) {
        _uiState.update {
            if (isRefresh) {
                it.copy(isRefreshing = true, errorMessage = null)
            } else {
                it.copy(
                    isLoading = it.podDetails == null,
                    isRefreshing = false,
                    errorMessage = null,
                )
            }
        }

        describeJob?.cancel()
        describeJob = viewModelScope.launch(dispatcherProvider.main) {
            when (val result =
                resourceRepository.describe(activeCluster.id(), ResourceKinds.Pods, namespace, podName)) {
                is Result.Success -> {
                    val details = result.data
                    val defaultContainer = details.containers.firstOrNull()?.name
                        ?: details.initContainers.firstOrNull()?.name
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            podDetails = details,
                            selectedContainer = it.selectedContainer ?: defaultContainer,
                        )
                    }
                }

                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = result.error.message,
                            isLoadingMetrics = it.isLoadingMetrics && it.podDetails != null,
                        )
                    }
                    _effects.send(PodDetailUiEffect.ShowMessage("Failed to describe pod: ${result.error.message}"))
                }
            }
        }
    }

    private fun openLogsIfSelected() {
        if (_uiState.value.selectedTab == PodDetailTab.LOGS) logs.open()
    }

    private fun deletePod() {
        val cid = activeClusterId ?: return
        _uiState.update { it.copy(isDeletingPod = true) }

        viewModelScope.launch(dispatcherProvider.main) {
            when (val result = deleteResource(cid, ResourceKinds.Pods, namespace, podName)) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(
                            isDeletingPod = false,
                            showDeleteConfirmDialog = false,
                        )
                    }
                    _effects.send(PodDetailUiEffect.ShowMessage("Pod '$podName' deleted"))
                    _effects.send(PodDetailUiEffect.NavigateBack)
                }

                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            isDeletingPod = false,
                            showDeleteConfirmDialog = false,
                        )
                    }
                    _effects.send(PodDetailUiEffect.ShowMessage("Failed to delete pod: ${result.error.message}"))
                }
            }
        }
    }

    override fun onCleared() {
        terminal.stop(notice = null)
        terminalEngine.destroy()
    }
}
