package dev.hridaya.kubenexus.presentation.services.create

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.common.CreateFlowData
import dev.hridaya.kubenexus.presentation.common.CreateStep
import dev.hridaya.kubenexus.presentation.common.components.CreateNamespaceDialog
import dev.hridaya.kubenexus.presentation.common.components.CreateReviewFields
import dev.hridaya.kubenexus.presentation.common.components.PreviewManifestBar
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.components.excludingBottom
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.appBarColors

@Composable
fun CreateServiceRoute(
    viewModel: CreateServiceViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    targetClusterName: String? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CreateServiceScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
        targetClusterName = targetClusterName,
    )
}

@Composable
fun CreateServiceScreen(
    uiState: CreateServiceUiState,
    onAction: (CreateServiceUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    targetClusterName: String? = null,
) {
    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.MediumFlexibleAppBarWithSubtitleExpandedHeight,
    )
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(text = "Create Service") },
                // Always visible, so the cluster the object lands on is never a guess.
                subtitle = {
                    Text(text = targetClusterName?.let { "on $it" } ?: "No active cluster")
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = AppIcons.Filled.Close,
                            contentDescription = "Close",
                        )
                    }
                },
                colors = appBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            if (uiState.step == CreateStep.FORM) {
                PreviewManifestBar(
                    enabled = uiState.fieldErrors.isEmpty(),
                    onClick = { onAction(CreateServiceUiAction.PreviewSubmitted) },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.excludingBottom())
                .consumeWindowInsets(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp + innerPadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (uiState.step) {
                CreateStep.FORM -> CreateServiceFormFields(
                    uiState = uiState,
                    onAction = onAction,
                )

                CreateStep.REVIEW -> CreateReviewFields(
                    reviewedYaml = uiState.reviewedYaml,
                    isSubmitting = uiState.isSubmitting,
                    errorMessage = uiState.errorMessage,
                    onYamlChange = { onAction(CreateServiceUiAction.ReviewedYamlChanged(it)) },
                    onDismissError = { onAction(CreateServiceUiAction.DismissError) },
                    onBack = { onAction(CreateServiceUiAction.BackToFormClicked) },
                    onApply = { onAction(CreateServiceUiAction.ApplySubmitted) },
                )
            }
        }
    }

    if (uiState.showCreateNamespaceDialog) {
        CreateNamespaceDialog(
            namespaceName = uiState.newNamespaceName,
            errorMessage = uiState.newNamespaceError,
            isCreating = uiState.isCreatingNamespace,
            onNameChanged = { onAction(CreateServiceUiAction.NewNamespaceNameChanged(it)) },
            onConfirm = { onAction(CreateServiceUiAction.CreateNamespaceSubmitted) },
            onDismiss = { onAction(CreateServiceUiAction.DismissCreateNamespaceClicked) },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CreateServiceFormPreview() {
    KubeNexusTheme {
        CreateServiceScreen(
            uiState = CreateServiceUiState(
                name = "my-service",
                selectorApp = "my-web-app",
                port = "80",
                targetPort = "8080",
                flow = CreateFlowData(
                    namespace = "default",
                    availableNamespaces = listOf("default", "kube-system", "monitoring"),
                ),
            ),
            onAction = {},
            onNavigateBack = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CreateServiceReviewPreview() {
    KubeNexusTheme {
        CreateServiceScreen(
            uiState = CreateServiceUiState(
                name = "my-service",
                selectorApp = "my-web-app",
                port = "80",
                targetPort = "8080",
                flow = CreateFlowData(
                    namespace = "default",
                    step = CreateStep.REVIEW,
                    generatedYaml = ServiceYamlPreviewSample,
                    reviewedYaml = ServiceYamlPreviewSample,
                    availableNamespaces = listOf("default", "kube-system"),
                ),
            ),
            onAction = {},
            onNavigateBack = {},
        )
    }
}

private val ServiceYamlPreviewSample = """
    apiVersion: v1
    kind: Service
    metadata:
      name: my-service
      namespace: default
""".trimIndent()
