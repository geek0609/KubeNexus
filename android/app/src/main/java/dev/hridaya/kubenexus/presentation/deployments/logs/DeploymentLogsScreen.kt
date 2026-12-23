package dev.hridaya.kubenexus.presentation.deployments.logs

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.share.LogExportHelper
import dev.hridaya.kubenexus.presentation.pods.components.GhosttyTerminalLogViewer
import dev.hridaya.kubenexus.presentation.pods.detail.components.PodDetailTopBar

@Composable
fun DeploymentLogsRoute(
    viewModel: DeploymentLogsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messenger = LocalAppMessenger.current

    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is DeploymentLogsUiEffect.ShowMessage -> messenger.show(effect.message)
                is DeploymentLogsUiEffect.LogsUploaded -> LogExportHelper.shareLink(
                    context,
                    messenger,
                    effect.url,
                    subject = uiState.deploymentName,
                )
            }
        }
    }

    // Tied to visibility, because the ViewModel outlives the UI.
    LifecycleStartEffect(viewModel) {
        viewModel.resumeStream()
        onStopOrDispose { viewModel.pauseStream() }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            PodDetailTopBar(
                podName = uiState.deploymentName,
                namespace = uiState.namespace,
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        GhosttyTerminalLogViewer(
            logs = uiState.logs,
            firstLineNumber = uiState.firstLogLineNumber,
            pasteProvider = uiState.logPasteProvider,
            onUploadLogs = viewModel::upload,
            isStreaming = uiState.isStreaming,
            onClearLogs = viewModel::clear,
            title = uiState.deploymentName,
            isFetching = uiState.isLoading,
            isConnected = uiState.isOnline,
            onFetch = { viewModel.fetch() },
            onFetchAll = { viewModel.fetch(all = true) },
            onToggleStream = {
                if (uiState.isStreaming) viewModel.stopStreaming() else viewModel.startStreaming()
            },
            modifier = Modifier
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}
