package dev.hridaya.kubenexus.presentation.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.deployments.create.CreateDeploymentRoute
import dev.hridaya.kubenexus.presentation.deployments.create.CreateDeploymentUiEffect
import dev.hridaya.kubenexus.presentation.deployments.create.CreateDeploymentViewModel
import dev.hridaya.kubenexus.presentation.home.HomeViewModel

@Composable
internal fun CreateDeploymentOverlay(
    homeViewModel: HomeViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val createDeploymentViewModel: CreateDeploymentViewModel = hiltViewModel(
        creationCallback = { factory: CreateDeploymentViewModel.Factory ->
            factory.create(
                clusterId = homeUiState.activeCluster?.id,
                namespace = "default",
                availableNamespaces = homeUiState.availableNamespaces,
            )
        },
    )
    HandleCreateEffects(createDeploymentViewModel.effects, homeViewModel, onDismiss) { effect ->
        (effect as? CreateDeploymentUiEffect.Created)?.let { "Deployment '${it.deploymentName}' created successfully" }
    }
    CreateDeploymentRoute(
        viewModel = createDeploymentViewModel,
        onNavigateBack = onDismiss,
        modifier = modifier,
        targetClusterName = homeUiState.activeCluster?.name,
    )
}
