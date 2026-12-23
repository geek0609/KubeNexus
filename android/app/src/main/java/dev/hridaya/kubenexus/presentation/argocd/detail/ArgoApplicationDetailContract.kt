package dev.hridaya.kubenexus.presentation.argocd.detail

import dev.hridaya.kubenexus.domain.resources.ArgoApplicationDetails
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState

data class ArgoApplicationDetailUiState(
    val name: String,
    val namespace: String,
    val detail: DetailState<ArgoApplicationDetails> = DetailState(),
    val showSyncDialog: Boolean = false,
    val isMutating: Boolean = false,
)

sealed interface ArgoApplicationDetailUiAction {
    data object Reload : ArgoApplicationDetailUiAction
    data object LoadEvents : ArgoApplicationDetailUiAction

    /** Has Argo CD look at the source again, while [Reload] only reads what it last found. */
    data object RefreshApplication : ArgoApplicationDetailUiAction
    data object OpenSyncDialog : ArgoApplicationDetailUiAction
    data object DismissSyncDialog : ArgoApplicationDetailUiAction
    data object ConfirmSync : ArgoApplicationDetailUiAction
}

sealed interface ArgoApplicationDetailUiEffect {
    data class ShowMessage(val message: String) : ArgoApplicationDetailUiEffect
}
