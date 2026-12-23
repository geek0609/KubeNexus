package dev.hridaya.kubenexus.presentation.portforward.sessions

import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession

/**
 * State of the global port-forward sessions sheet. [sessions] mirrors the manager flow
 * verbatim, including stopped tunnels that can still be undone or retried.
 */
data class PortForwardSessionsUiState(
    val sessions: List<ActivePortForwardSession> = emptyList(),
) {
    /** Tunnels that are not stopped. */
    val activeCount: Int get() = sessions.count { it.isActive }

    /** Drives the top-bar button: null hides it, zero shows it without a number. */
    val badgeCount: Int? get() = activeCount.takeIf { sessions.isNotEmpty() }

    /** "Stop all" is offered only when more than one live row exists. */
    val canStopAll: Boolean get() = activeCount > 1
}

sealed interface PortForwardSessionsUiAction {
    data class Stop(val handleId: String) : PortForwardSessionsUiAction

    /** Undoes a stop, or retries a tunnel that failed. */
    data class Restart(val handleId: String) : PortForwardSessionsUiAction

    data class Dismiss(val handleId: String) : PortForwardSessionsUiAction

    data object StopAllActive : PortForwardSessionsUiAction
}
