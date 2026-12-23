package dev.hridaya.kubenexus.presentation.headlamp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.flatMap
import dev.hridaya.kubenexus.core.di.ApplicationScope
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.headlamp.HeadlampService
import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.portforward.ObservePortForwardSessionsUseCase
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionStatus
import dev.hridaya.kubenexus.domain.portforward.ResolveServiceForwardTargetUseCase
import dev.hridaya.kubenexus.domain.portforward.StartServicePortForwardUseCase
import dev.hridaya.kubenexus.domain.resources.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.portforward.defaultLocalPort
import dev.hridaya.kubenexus.presentation.portforward.takenLocalPorts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/** Opens Headlamp in the browser through a port-forward, reusing one that is already running. */
@HiltViewModel
class HeadlampViewModel @Inject constructor(
    observePortForwardSessions: ObservePortForwardSessionsUseCase,
    private val describeResource: DescribeResourceUseCase,
    private val resolveServiceForwardTarget: ResolveServiceForwardTargetUseCase,
    private val startServicePortForward: StartServicePortForwardUseCase,
    activeCluster: ActiveCluster,
    // Not viewModelScope: leaving mid-start would leave a tunnel nothing tracks.
    @param:ApplicationScope private val externalScope: CoroutineScope,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private val sessions = observePortForwardSessions()

    private val _uiState = MutableStateFlow(HeadlampUiState())
    val uiState: StateFlow<HeadlampUiState> = _uiState.asStateFlow()

    private val _effects = Channel<HeadlampUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    /** One start at a time, so a repeated tap finds the first one's forward and local port. */
    private val startLock = Mutex()

    init {
        viewModelScope.launch(dispatcherProvider.main) {
            activeCluster.state.map { it.cluster?.id }.distinctUntilChanged().collect { clusterId ->
                if (_uiState.value.opening?.clusterId != clusterId) stopWaiting()
            }
        }
    }

    fun onAction(action: HeadlampUiAction) {
        when (action) {
            is HeadlampUiAction.Open -> open(action.service)
            HeadlampUiAction.BrowserOpened, HeadlampUiAction.StopWaiting -> stopWaiting()
        }
    }

    private fun open(service: HeadlampService) {
        if (_uiState.value.opening == service) return
        _uiState.value = HeadlampUiState(opening = service)

        externalScope.launch(dispatcherProvider.main) {
            val result = startLock.withLock {
                if (_uiState.value.opening != service) return@launch
                forward(service)
            }
            if (_uiState.value.opening != service) return@launch
            when (result) {
                is Result.Success ->
                    _uiState.value = HeadlampUiState(url = result.data.localUrl)

                is Result.Error -> {
                    stopWaiting()
                    _effects.send(HeadlampUiEffect.ShowMessage("Couldn't open Headlamp. ${result.error.message}"))
                }
            }
        }
    }

    private fun stopWaiting() {
        _uiState.value = HeadlampUiState()
    }

    private suspend fun forward(service: HeadlampService): Result<ActivePortForwardSession> {
        if (sessions.value.forwardTo(service) == null) {
            val started = start(service)
            if (started is Result.Error) return started
        }
        // A forward in error is still reconnecting: it becomes ready again or stops.
        val session = sessions.map { it.forwardTo(service) }
            .first { it == null || it.status == PortForwardSessionStatus.READY }
        return if (session != null) {
            Result.Success(session)
        } else {
            Result.Error(AppError.Network("The connection was closed."))
        }
    }

    private suspend fun start(service: HeadlampService): Result<String> {
        val details = describeResource(
            service.clusterId,
            ResourceKinds.Services,
            service.namespace,
            service.name,
        )
        return details
            .flatMap { resolveServiceForwardTarget(service.clusterId, it, service.port) }
            .flatMap { target ->
                val localPort = defaultLocalPort(service.port, sessions.value.takenLocalPorts())
                    ?: return Result.Error(AppError.Validation("No free local port is left."))
                startServicePortForward(
                    clusterId = service.clusterId,
                    namespace = service.namespace,
                    serviceName = service.name,
                    localPort = localPort,
                    servicePort = service.port,
                    target = target,
                )
            }
    }
}

private fun List<ActivePortForwardSession>.forwardTo(
    service: HeadlampService,
): ActivePortForwardSession? {
    val forwards = filter {
        it.isActive &&
                it.clusterId == service.clusterId &&
                it.namespace == service.namespace &&
                it.serviceName == service.name &&
                it.remotePort == service.port
    }
    return forwards.find { it.status == PortForwardSessionStatus.READY } ?: forwards.firstOrNull()
}
