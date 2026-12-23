package dev.hridaya.kubenexus.presentation.headlamp

import dev.hridaya.kubenexus.domain.headlamp.HeadlampService

data class HeadlampUiState(
    /** The install the user is waiting for; null once it opened, failed or they moved on. */
    val opening: HeadlampService? = null,
    /** Set when the browser should open, until [HeadlampUiAction.BrowserOpened]. */
    val url: String? = null,
)

sealed interface HeadlampUiAction {
    data class Open(val service: HeadlampService) : HeadlampUiAction
    data object BrowserOpened : HeadlampUiAction

    /** Keeps a forward that is starting, but no longer opens the browser on it. */
    data object StopWaiting : HeadlampUiAction
}

sealed interface HeadlampUiEffect {
    data class ShowMessage(val message: String) : HeadlampUiEffect
}
