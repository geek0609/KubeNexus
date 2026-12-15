package dev.hridaya.kubenexus.presentation.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.home.HomeViewModel
import dev.hridaya.kubenexus.presentation.services.create.CreateServiceRoute
import dev.hridaya.kubenexus.presentation.services.create.CreateServiceUiEffect
import dev.hridaya.kubenexus.presentation.services.create.CreateServiceViewModel

@Composable
internal fun CreateServiceOverlay(
    homeViewModel: HomeViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val createServiceViewModel: CreateServiceViewModel = hiltViewModel(
        creationCallback = { factory: CreateServiceViewModel.Factory ->
            factory.create(
                clusterId = homeUiState.activeCluster?.id,
                namespace = "default",
                availableNamespaces = homeUiState.availableNamespaces,
            )
        },
    )
    HandleCreateEffects(createServiceViewModel.effects, homeViewModel, onDismiss) { effect ->
        (effect as? CreateServiceUiEffect.Created)?.let { "Service '${it.serviceName}' created successfully" }
    }
    CreateServiceRoute(
        viewModel = createServiceViewModel,
        onNavigateBack = onDismiss,
        modifier = modifier,
        targetClusterName = homeUiState.activeCluster?.name,
    )
}
