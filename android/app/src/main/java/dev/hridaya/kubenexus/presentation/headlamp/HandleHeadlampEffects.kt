package dev.hridaya.kubenexus.presentation.headlamp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger

/**
 * Opens the browser once Headlamp's forward is ready and shows why it could not be. The browser
 * waits for the notification permission dialog to close, and is not opened after leaving.
 */
@Composable
internal fun HandleHeadlampEffects(uiState: HeadlampUiState, viewModel: HeadlampViewModel) {
    val messenger = LocalAppMessenger.current
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is HeadlampUiEffect.ShowMessage -> messenger.show(effect.message)
            }
        }
    }
    LifecycleResumeEffect(uiState.url) {
        uiState.url?.let { url ->
            viewModel.onAction(HeadlampUiAction.BrowserOpened)
            runCatching { uriHandler.openUri(url) }
                .onFailure { messenger.show("No browser can open $url") }
        }
        onPauseOrDispose {}
    }
    LifecycleStartEffect(viewModel) {
        onStopOrDispose { viewModel.onAction(HeadlampUiAction.StopWaiting) }
    }
}
