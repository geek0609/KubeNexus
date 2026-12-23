package dev.hridaya.kubenexus.presentation.portforward.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.di.ApplicationScope
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The app-wide port-forward list and what can be done to its rows. */
@HiltViewModel
class PortForwardSessionsViewModel @Inject constructor(
    private val portForwardSessionRepository: PortForwardSessionRepository,
    // Not viewModelScope: leaving the screen mid-restart would leave a tunnel nothing tracks.
    @param:ApplicationScope private val externalScope: CoroutineScope,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PortForwardSessionsUiState())
    val uiState: StateFlow<PortForwardSessionsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            portForwardSessionRepository.sessions.collect { _uiState.value = PortForwardSessionsUiState(it) }
        }
    }

    fun onAction(action: PortForwardSessionsUiAction) {
        when (action) {
            is PortForwardSessionsUiAction.Stop -> stop(action.handleId)
            is PortForwardSessionsUiAction.Restart ->
                externalScope.launch { portForwardSessionRepository.restart(action.handleId) }

            is PortForwardSessionsUiAction.Dismiss -> portForwardSessionRepository.dismiss(action.handleId)
            PortForwardSessionsUiAction.StopAllActive ->
                _uiState.value.sessions.filter { it.isActive }.forEach { stop(it.handleId) }
        }
    }

    private fun stop(handleId: String) {
        externalScope.launch { portForwardSessionRepository.stop(handleId) }
    }
}
