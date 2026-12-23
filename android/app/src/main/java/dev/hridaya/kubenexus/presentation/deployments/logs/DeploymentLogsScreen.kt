package dev.hridaya.kubenexus.presentation.deployments.logs

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.presentation.common.components.DetailTopBar
import dev.hridaya.kubenexus.presentation.logs.LogReaderEffects
import dev.hridaya.kubenexus.presentation.logs.components.LogViewer

@Composable
fun DeploymentLogsRoute(
    viewModel: DeploymentLogsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LogReaderEffects(viewModel.logs, title = viewModel.deploymentName)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            DetailTopBar(
                title = viewModel.deploymentName,
                subtitle = viewModel.namespace,
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        LogViewer(
            logs = viewModel.logs,
            title = viewModel.deploymentName,
            modifier = Modifier
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}
