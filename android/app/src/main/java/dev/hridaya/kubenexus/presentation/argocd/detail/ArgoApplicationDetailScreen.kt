package dev.hridaya.kubenexus.presentation.argocd.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.resources.ArgoDestination
import dev.hridaya.kubenexus.domain.resources.ArgoOperation
import dev.hridaya.kubenexus.domain.resources.ArgoSource
import dev.hridaya.kubenexus.domain.resources.ArgoSyncPolicy
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.presentation.argocd.detail.components.ArgoDestinationSection
import dev.hridaya.kubenexus.presentation.argocd.detail.components.ArgoOperationSection
import dev.hridaya.kubenexus.presentation.argocd.detail.components.ArgoSourcesSection
import dev.hridaya.kubenexus.presentation.argocd.detail.components.ArgoStatusCard
import dev.hridaya.kubenexus.presentation.argocd.detail.components.SyncArgoApplicationDialog
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.LargeActionButton
import dev.hridaya.kubenexus.presentation.resources.detail.DetailScaffold
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState
import dev.hridaya.kubenexus.presentation.resources.detail.EventsAccordion
import dev.hridaya.kubenexus.presentation.resources.detail.GenericDetailContent
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun ArgoApplicationDetailRoute(
    viewModel: ArgoApplicationDetailViewModel,
    onNavigateBack: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalAppMessenger.current
    LaunchedEffect(viewModel) { viewModel.onAction(ArgoApplicationDetailUiAction.Reload) }
    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ArgoApplicationDetailUiEffect.ShowMessage -> messenger.show(effect.message)
            }
        }
    }
    ArgoApplicationDetailScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        onEdit = onEdit,
        modifier = modifier,
    )
}

@Composable
fun ArgoApplicationDetailScreen(
    uiState: ArgoApplicationDetailUiState,
    onAction: (ArgoApplicationDetailUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val detail = uiState.detail
    DetailScaffold(
        name = uiState.name,
        namespace = uiState.namespace,
        state = detail,
        onRefresh = { onAction(ArgoApplicationDetailUiAction.Reload) },
        onNavigateBack = onNavigateBack,
        modifier = modifier,
        actions = {
            if (detail.details != null) {
                IconButton(onClick = onEdit, shapes = IconButtonDefaults.shapes()) {
                    Icon(imageVector = AppIcons.Outlined.Edit, contentDescription = "Edit")
                }
            }
        },
    ) { details, bottomInset ->
        GenericDetailContent(details.manifest, bottomInset) {
            ArgoStatusCard(details)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LargeActionButton(
                    text = "Refresh",
                    onClick = { onAction(ArgoApplicationDetailUiAction.RefreshApplication) },
                    icon = AppIcons.Outlined.Refresh,
                    enabled = !uiState.isMutating,
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    modifier = Modifier.weight(1f),
                )
                LargeActionButton(
                    text = "Sync",
                    onClick = { onAction(ArgoApplicationDetailUiAction.OpenSyncDialog) },
                    icon = AppIcons.Outlined.Sync,
                    enabled = !uiState.isMutating,
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    modifier = Modifier.weight(1f),
                )
            }
            ArgoOperationSection(details)
            ArgoSourcesSection(details.sources)
            ArgoDestinationSection(details)
            EventsAccordion(
                events = detail.events,
                onRetry = { onAction(ArgoApplicationDetailUiAction.LoadEvents) },
            )
        }
    }

    if (uiState.showSyncDialog) {
        SyncArgoApplicationDialog(
            name = uiState.name,
            onConfirm = { onAction(ArgoApplicationDetailUiAction.ConfirmSync) },
            onDismiss = { onAction(ArgoApplicationDetailUiAction.DismissSyncDialog) },
        )
    }
}

@PreviewScreenSizes
@Composable
private fun ArgoApplicationDetailScreenPreview() {
    KubeNexusTheme {
        ArgoApplicationDetailScreen(
            uiState = ArgoApplicationDetailUiState(
                name = "guestbook",
                namespace = "argocd",
                detail = DetailState(
                    details = ArgoApplicationDetails(
                        manifest = GenericObjectDetails(
                            name = "guestbook",
                            namespace = "argocd",
                            creationTimestampMillis = System.currentTimeMillis(),
                            labels = emptyMap(),
                            annotations = emptyMap(),
                            type = null,
                            entries = emptyList(),
                            sensitive = false,
                            fields = "{}",
                        ),
                        healthStatus = "Degraded",
                        healthMessage = "Deployment has minimum availability problems",
                        syncStatus = "OutOfSync",
                        project = "default",
                        sources = listOf(
                            ArgoSource(
                                repoUrl = "https://github.com/argoproj/argocd-example-apps",
                                path = "guestbook",
                                chart = null,
                                ref = null,
                                targetRevision = "main",
                            ),
                        ),
                        destination = ArgoDestination(
                            server = "https://kubernetes.default.svc",
                            clusterName = null,
                            namespace = "guestbook",
                        ),
                        lastOperation = ArgoOperation(
                            phase = "Succeeded",
                            message = "successfully synced (all tasks run)",
                            startedAtMillis = System.currentTimeMillis(),
                            finishedAtMillis = System.currentTimeMillis(),
                        ),
                        operationInProgress = false,
                        isDeleting = false,
                        resourceVersion = "1",
                        syncPolicy = ArgoSyncPolicy(),
                    ),
                    isLoading = false,
                    events = Result.Success(emptyList()),
                ),
            ),
            onAction = {},
            onNavigateBack = {},
            onEdit = {},
        )
    }
}
