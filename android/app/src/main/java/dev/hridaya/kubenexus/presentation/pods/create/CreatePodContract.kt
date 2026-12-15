package dev.hridaya.kubenexus.presentation.pods.create

import dev.hridaya.kubenexus.presentation.common.CreateFlowData
import dev.hridaya.kubenexus.presentation.common.CreateFlowFields
import dev.hridaya.kubenexus.presentation.common.CreateFlowState

data class CreatePodUiState(
    val name: String = "",
    val image: String = "",
    /** Blank means no port. */
    val containerPort: String = "",
    override val flow: CreateFlowData = CreateFlowData(),
) : CreateFlowState<CreatePodUiState>, CreateFlowFields by flow {
    override fun withFlow(flow: CreateFlowData) = copy(flow = flow)
}

sealed interface CreatePodUiAction {
    data class NameChanged(val value: String) : CreatePodUiAction
    data class ImageChanged(val value: String) : CreatePodUiAction
    data class ContainerPortChanged(val value: String) : CreatePodUiAction
    data class NamespaceSelected(val namespace: String) : CreatePodUiAction
    data object PreviewSubmitted : CreatePodUiAction
    data object BackToFormClicked : CreatePodUiAction
    data object ApplySubmitted : CreatePodUiAction
    data class ReviewedYamlChanged(val value: String) : CreatePodUiAction
    data object DismissError : CreatePodUiAction
    data object CreateNamespaceClicked : CreatePodUiAction
    data object DismissCreateNamespaceClicked : CreatePodUiAction
    data class NewNamespaceNameChanged(val value: String) : CreatePodUiAction
    data object CreateNamespaceSubmitted : CreatePodUiAction
    data object Reset : CreatePodUiAction
}

sealed interface CreatePodUiEffect {
    data class Created(val podName: String) : CreatePodUiEffect
    data object NamespaceCreated : CreatePodUiEffect
}
