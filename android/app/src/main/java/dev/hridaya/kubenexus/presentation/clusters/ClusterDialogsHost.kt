package dev.hridaya.kubenexus.presentation.clusters

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.clusters.components.ClusterInfoSheet
import dev.hridaya.kubenexus.presentation.clusters.components.DeleteClusterDialog
import dev.hridaya.kubenexus.presentation.clusters.components.EditClusterDialog
import dev.hridaya.kubenexus.presentation.clusters.components.ErrorDialog

/** What a cluster's actions open, and why one failed, shown over whichever screen asked. */
@Composable
fun ClusterDialogsHost(viewModel: ClustersViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onAction = viewModel::onAction

    state.renaming?.let { cluster ->
        EditClusterDialog(
            cluster = cluster,
            onDismiss = { onAction(ClustersUiAction.DismissRename) },
            onSaveName = { id, newName -> onAction(ClustersUiAction.Rename(id, newName)) },
        )
    }

    state.info?.let { info ->
        ClusterInfoSheet(state = info, onDismiss = { onAction(ClustersUiAction.DismissInfo) })
    }

    state.deleting?.let { cluster ->
        DeleteClusterDialog(
            cluster = cluster,
            onDismiss = { onAction(ClustersUiAction.DismissDelete) },
            onConfirmDelete = { id -> onAction(ClustersUiAction.Delete(id)) },
        )
    }

    state.error?.let { error ->
        ErrorDialog(data = error, onDismiss = { onAction(ClustersUiAction.DismissError) })
    }
}
