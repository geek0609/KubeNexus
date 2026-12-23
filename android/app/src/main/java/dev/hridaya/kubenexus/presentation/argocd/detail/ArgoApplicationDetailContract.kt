package dev.hridaya.kubenexus.presentation.argocd.detail

import dev.hridaya.kubenexus.domain.resources.ArgoApplicationDetails
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState

data class ArgoApplicationDetailUiState(
    val name: String,
    val namespace: String,
    val detail: DetailState<ArgoApplicationDetails> = DetailState(),
)

sealed interface ArgoApplicationDetailUiAction {
    data object Reload : ArgoApplicationDetailUiAction
    data object LoadEvents : ArgoApplicationDetailUiAction
}
