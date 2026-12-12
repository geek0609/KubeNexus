package dev.hridaya.kubenexus.presentation.portforward

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Lifecycle of a single port-forward tunnel. */
enum class PortForwardStatus {
    /** Request accepted, waiting for the listener-ready callback. */
    STARTING,

    /** The local listener on 127.0.0.1 is accepting connections. */
    READY,

    /** The tunnel failed; [ActivePortForward.message] carries the reason. */
    ERROR,
}

/**
 * One port-forward tunnel owned by this screen. [handleId] is the opaque token
 * returned by the repository and used to stop the session.
 */
data class ActivePortForward(
    val handleId: String,
    val namespace: String,
    val podName: String,
    val localPort: Int,
    val remotePort: Int,
    val status: PortForwardStatus = PortForwardStatus.STARTING,
    val message: String? = null,
) {
    val localAddress: String get() = "127.0.0.1:$localPort"
    val targetLabel: String get() = "$podName:$remotePort"
}

/**
 * State of the port-forward UX for one pod. The decrypted kubeconfig and
 * cluster identity are deliberately absent: they live only inside the
 * ViewModel.
 */
data class PortForwardUiState(
    val activeForwards: List<ActivePortForward> = emptyList(),
    /** Local ports held by any active forward on this device, whatever its cluster or target. */
    val takenLocalPorts: Set<Int> = emptySet(),
    val isStarting: Boolean = false,
    val error: String? = null,
)

sealed interface PortForwardUiAction {
    data class StartForward(val localPort: Int, val remotePort: Int) : PortForwardUiAction
    data class StopForward(val handleId: String) : PortForwardUiAction
    data object DismissError : PortForwardUiAction
}

/** Calls [onClose] once a start the dialog asked for has finished without an error. */
@Composable
fun CloseWhenStarted(uiState: PortForwardUiState, onClose: () -> Unit) {
    var wasStarting by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isStarting, uiState.error) {
        if (wasStarting && !uiState.isStarting && uiState.error == null) onClose()
        wasStarting = uiState.isStarting
    }
}
