package dev.hridaya.kubenexus.presentation.portforward

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession

/** Local ports are device-wide, so every active forward holds one, whatever its cluster. */
internal fun List<ActivePortForwardSession>.takenLocalPorts(): Set<Int> =
    filter { it.isActive }.mapTo(HashSet()) { it.localPort }

/**
 * State of the port-forward UX for one service. The decrypted kubeconfig and
 * cluster identity are deliberately absent: they live only inside the
 * ViewModel.
 */
data class PortForwardUiState(
    val forwards: List<ActivePortForwardSession> = emptyList(),
    /** Local ports held by any active forward on this device, whatever its cluster or service. */
    val takenLocalPorts: Set<Int> = emptySet(),
    val isStarting: Boolean = false,
    val error: String? = null,
)

/** Calls [onClose] once a start the dialog asked for has finished without an error. */
@Composable
fun CloseWhenStarted(uiState: PortForwardUiState, onClose: () -> Unit) {
    var wasStarting by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isStarting, uiState.error) {
        if (wasStarting && !uiState.isStarting && uiState.error == null) onClose()
        wasStarting = uiState.isStarting
    }
}
