package dev.hridaya.kubenexus.presentation.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.home.components.AddClusterBottomSheet
import dev.hridaya.kubenexus.presentation.home.components.ErrorDialog

/** The add-cluster sheet and its failure dialog, shown over whichever screen opened them. */
@Composable
fun AddClusterHost(viewModel: AddClusterViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onAction = viewModel::onAction

    if (state.isSheetOpen) {
        AddClusterBottomSheet(
            kubeconfigInput = state.kubeconfigInput,
            customClusterName = state.customClusterName,
            kubeconfigError = state.kubeconfigError,
            isConnecting = state.isConnecting,
            onKubeconfigChanged = { onAction(AddClusterUiAction.KubeconfigInputChanged(it)) },
            onClusterNameChanged = { onAction(AddClusterUiAction.ClusterNameChanged(it)) },
            onFileImported = { content, name ->
                onAction(
                    AddClusterUiAction.FileImported(
                        content,
                        name
                    )
                )
            },
            onFileImportFailed = { onAction(AddClusterUiAction.FileImportFailed(it)) },
            onConnectAndSave = { onAction(AddClusterUiAction.Submit) },
            onDismiss = { onAction(AddClusterUiAction.Dismiss) },
        )
    }

    state.errorDialogData?.let { data ->
        ErrorDialog(data = data, onDismiss = { onAction(AddClusterUiAction.DismissErrorDialog) })
    }
}
