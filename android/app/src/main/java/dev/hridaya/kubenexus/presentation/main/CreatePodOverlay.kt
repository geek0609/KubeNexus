package dev.hridaya.kubenexus.presentation.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.home.HomeViewModel
import dev.hridaya.kubenexus.presentation.pods.create.CreatePodRoute
import dev.hridaya.kubenexus.presentation.pods.create.CreatePodUiEffect
import dev.hridaya.kubenexus.presentation.pods.create.CreatePodViewModel

@Composable
internal fun CreatePodOverlay(
    homeViewModel: HomeViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val createPodViewModel: CreatePodViewModel = hiltViewModel(
        creationCallback = { factory: CreatePodViewModel.Factory ->
            factory.create(
                clusterId = homeUiState.activeCluster?.id,
                namespace = "default",
                availableNamespaces = homeUiState.availableNamespaces,
            )
        },
    )
    HandleCreateEffects(createPodViewModel.effects, homeViewModel, onDismiss) { effect ->
        (effect as? CreatePodUiEffect.Created)?.let { "Pod '${it.podName}' created successfully" }
    }
    CreatePodRoute(
        viewModel = createPodViewModel,
        onNavigateBack = onDismiss,
        modifier = modifier,
        targetClusterName = homeUiState.activeCluster?.name,
    )
}
