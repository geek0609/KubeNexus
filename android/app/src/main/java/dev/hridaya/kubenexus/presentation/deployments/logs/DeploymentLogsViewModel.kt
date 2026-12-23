package dev.hridaya.kubenexus.presentation.deployments.logs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.LogPasteProvider
import dev.hridaya.kubenexus.domain.model.resource.NamespaceScope
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.usecase.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.GetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.usecase.GetPodLogsUseCase
import dev.hridaya.kubenexus.domain.usecase.ListResourcesUseCase
import dev.hridaya.kubenexus.domain.usecase.StreamPodLogsUseCase
import dev.hridaya.kubenexus.domain.usecase.UploadLogsUseCase
import dev.hridaya.kubenexus.presentation.common.NO_ACTIVE_CLUSTER_MESSAGE
import dev.hridaya.kubenexus.presentation.pods.detail.LOG_BATCH_WINDOW_MS
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailViewModel.Companion.MAX_LOG_LINES
import dev.hridaya.kubenexus.presentation.pods.detail.appendCapped
import dev.hridaya.kubenexus.presentation.pods.detail.batched
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DeploymentLogsUiState(
    val deploymentName: String,
    val namespace: String,
    val logs: List<String> = emptyList(),
    /** The line number of `logs[0]`; it grows as the line cap drops the oldest lines. */
    val firstLogLineNumber: Int = 1,
    val logPasteProvider: LogPasteProvider = LogPasteProvider.DEFAULT,
    val isStreaming: Boolean = false,
    val isLoading: Boolean = false,
    val isOnline: Boolean = true,
)

sealed interface DeploymentLogsUiEffect {
    data class ShowMessage(val message: String) : DeploymentLogsUiEffect
    data class LogsUploaded(val url: String) : DeploymentLogsUiEffect
}

/** One container; [tag] starts each of its lines, and is empty when it is the only one. */
private data class LogSource(val podName: String, val container: String?, val tag: String)

/**
 * The logs of every container a Deployment runs, in one view.
 *
 * Fetched logs are grouped by container, because lines carry no timestamp to merge them by.
 * Streamed lines appear in the order they arrive.
 */
@HiltViewModel(assistedFactory = DeploymentLogsViewModel.Factory::class)
class DeploymentLogsViewModel @AssistedInject constructor(
    @Assisted("deploymentName") private val deploymentName: String,
    @Assisted("namespace") private val namespace: String,
    private val getActiveClusterUseCase: GetActiveClusterUseCase,
    private val describeResource: DescribeResourceUseCase,
    private val listResources: ListResourcesUseCase,
    private val getPodLogsUseCase: GetPodLogsUseCase,
    private val streamPodLogsUseCase: StreamPodLogsUseCase,
    private val uploadLogsUseCase: UploadLogsUseCase,
    private val networkMonitor: NetworkMonitor,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("deploymentName") deploymentName: String,
            @Assisted("namespace") namespace: String,
        ): DeploymentLogsViewModel
    }

    private val _uiState = MutableStateFlow(DeploymentLogsUiState(deploymentName, namespace))
    val uiState: StateFlow<DeploymentLogsUiState> = _uiState.asStateFlow()

    private val _effects = Channel<DeploymentLogsUiEffect>(Channel.BUFFERED)
    val effects: Flow<DeploymentLogsUiEffect> = _effects.receiveAsFlow()

    /** The running fetch or stream; starting either one replaces it. */
    private var logsJob: Job? = null
    private var resumeStreamOnStart = false

    init {
        viewModelScope.launch(dispatcherProvider.main) {
            uploadLogsUseCase.provider.collect { provider ->
                _uiState.update { it.copy(logPasteProvider = provider) }
            }
        }
        fetch()
        observeNetwork()
    }

    private fun observeNetwork() {
        viewModelScope.launch(dispatcherProvider.main) {
            networkMonitor.isOnline.collect { online ->
                val before = _uiState.value
                _uiState.update { it.copy(isOnline = online) }
                if (online && !before.isOnline) {
                    fetch()
                } else if (!online && before.isStreaming) {
                    stopStreaming()
                    append(listOf("[Network disconnected - log stream stopped]"))
                }
            }
        }
    }

    /** Reads the newest lines of every container, or as many as the view can hold if [all]. */
    fun fetch(all: Boolean = false) {
        logsJob?.cancel()
        _uiState.update { it.copy(isLoading = true, isStreaming = false) }
        logsJob = viewModelScope.launch(dispatcherProvider.main) {
            val clusterId = getActiveClusterUseCase().firstOrNull()?.id
            val lines = when (val sources = findSources(clusterId)) {
                is Result.Success -> readAll(clusterId, sources.data, all)
                is Result.Error -> listOf("Error fetching logs: ${sources.error.message}")
            }
            _uiState.update { it.copy(isLoading = false, logs = lines, firstLogLineNumber = 1) }
        }
    }

    // shortcut: pods created after the stream starts are not followed, re-list pods when a
    // stream ends if watching a rollout without restarting the stream matters.
    fun startStreaming() {
        logsJob?.cancel()
        _uiState.update {
            it.copy(
                logs = emptyList(),
                firstLogLineNumber = 1,
                isStreaming = true,
                isLoading = false,
            )
        }
        logsJob = viewModelScope.launch(dispatcherProvider.main) {
            val clusterId = getActiveClusterUseCase().firstOrNull()?.id
            when (val sources = findSources(clusterId)) {
                is Result.Success -> {
                    if (sources.data.isEmpty()) append(listOf(NO_PODS_MESSAGE))
                    val tail = tailFor(sources.data, all = false)
                    sources.data.map { follow(clusterId, it, tail) }
                        .merge()
                        .batched(LOG_BATCH_WINDOW_MS)
                        .collect(::append)
                }

                is Result.Error -> append(listOf("Error streaming logs: ${sources.error.message}"))
            }
            _uiState.update { it.copy(isStreaming = false) }
        }
    }

    fun stopStreaming() {
        if (!_uiState.value.isStreaming) return
        logsJob?.cancel()
        _uiState.update { it.copy(isStreaming = false) }
    }

    /** Closes a live stream while the screen is hidden; [resumeStream] reopens it. */
    fun pauseStream() {
        if (!_uiState.value.isStreaming) return
        stopStreaming()
        resumeStreamOnStart = true
    }

    fun resumeStream() {
        if (!resumeStreamOnStart) return
        resumeStreamOnStart = false
        if (_uiState.value.isOnline) startStreaming()
    }

    fun clear() = _uiState.update { it.copy(logs = emptyList(), firstLogLineNumber = 1) }

    /** Sends what the confirmation showed, not whatever has streamed in since. */
    fun upload(provider: LogPasteProvider, text: String) {
        viewModelScope.launch(dispatcherProvider.main) {
            _effects.send(
                when (val result = uploadLogsUseCase(provider, text)) {
                    is Result.Success -> DeploymentLogsUiEffect.LogsUploaded(result.data)
                    is Result.Error ->
                        DeploymentLogsUiEffect.ShowMessage("Export failed: ${result.error.message}")
                },
            )
        }
    }

    /** Looked up for every fetch and stream, because a rollout replaces the pods. */
    private suspend fun findSources(clusterId: String?): Result<List<LogSource>> {
        if (clusterId == null) return Result.Error(AppError.NotFound(NO_ACTIVE_CLUSTER_MESSAGE))
        val details = when (
            val result =
                describeResource(clusterId, ResourceKinds.Deployments, namespace, deploymentName)
        ) {
            is Result.Success -> result.data
            is Result.Error -> return result
        }
        // An empty selector would list every pod in the namespace.
        if (details.selectorMatchLabels.isEmpty()) return Result.Success(emptyList())
        val pods = when (
            val result = listResources(
                clusterId = clusterId,
                kind = ResourceKinds.Pods,
                scope = NamespaceScope.Only(namespace),
                matchLabels = details.selectorMatchLabels,
            )
        ) {
            is Result.Success -> result.data
            is Result.Error -> return result
        }
        val sources = pods.flatMap { pod ->
            val shortName = pod.name.substringAfterLast('-')
            if (pod.containerNames.size > 1) {
                pod.containerNames.map { LogSource(pod.name, it, "[$shortName/$it] ") }
            } else {
                listOf(LogSource(pod.name, pod.containerNames.firstOrNull(), "[$shortName] "))
            }
        }
        return Result.Success(sources.singleOrNull()?.let { listOf(it.copy(tag = "")) } ?: sources)
    }

    /** A container that cannot be read reports so on its own line, and the others still show. */
    private suspend fun readAll(
        clusterId: String?,
        sources: List<LogSource>,
        all: Boolean,
    ): List<String> = coroutineScope {
        if (sources.isEmpty()) return@coroutineScope listOf(NO_PODS_MESSAGE)
        val tail = tailFor(sources, all)
        sources.map { source ->
            async {
                val result =
                    getPodLogsUseCase(clusterId, namespace, source.podName, source.container, tail)
                when (result) {
                    is Result.Success -> result.data.lines().filter { it.isNotBlank() }
                    is Result.Error -> listOf("Error fetching logs: ${result.error.message}")
                }.map { source.tag + it }
            }
        }.awaitAll().flatten().takeLast(MAX_LOG_LINES)
    }

    private fun follow(clusterId: String?, source: LogSource, tail: Long): Flow<String> =
        streamPodLogsUseCase(clusterId, namespace, source.podName, source.container, tail)
            .onCompletion { cause -> if (cause == null) emit("[Log stream ended]") }
            .catch { emit("[Log stream closed: ${it.message}]") }
            .map { source.tag + it }

    /** Lines to ask of each container, so that together they fit the view and none is pushed out. */
    private fun tailFor(sources: List<LogSource>, all: Boolean): Long {
        val share = (MAX_LOG_LINES / sources.size.coerceAtLeast(1)).coerceAtLeast(1).toLong()
        return if (all) share else share.coerceAtMost(DEFAULT_TAIL_LINES)
    }

    private fun append(lines: List<String>) = _uiState.update {
        val next = it.logs.appendCapped(lines)
        it.copy(
            logs = next,
            firstLogLineNumber = it.firstLogLineNumber + (it.logs.size + lines.size - next.size),
        )
    }

    private companion object {
        const val DEFAULT_TAIL_LINES = 250L
        const val NO_PODS_MESSAGE = "[This deployment has no pods]"
    }
}
