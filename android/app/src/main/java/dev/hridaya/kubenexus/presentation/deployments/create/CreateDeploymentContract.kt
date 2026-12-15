package dev.hridaya.kubenexus.presentation.deployments.create

import dev.hridaya.kubenexus.domain.model.DeploymentDraft
import dev.hridaya.kubenexus.presentation.common.CreateFlowData
import dev.hridaya.kubenexus.presentation.common.CreateFlowFields
import dev.hridaya.kubenexus.presentation.common.CreateFlowState

data class CreateDeploymentUiState(
    val name: String = "",
    val image: String = "",
    val replicas: String = DeploymentDraft.DEFAULT_REPLICAS.toString(),
    val containerPort: String = DeploymentDraft.DEFAULT_CONTAINER_PORT.toString(),
    val serviceType: String = DeploymentDraft.SERVICE_TYPE_NONE,
    val servicePort: String = DeploymentDraft.DEFAULT_SERVICE_PORT.toString(),
    override val flow: CreateFlowData = CreateFlowData(),
) : CreateFlowState<CreateDeploymentUiState>, CreateFlowFields by flow {
    override fun withFlow(flow: CreateFlowData) = copy(flow = flow)
}

sealed interface CreateDeploymentUiAction {
    data class NameChanged(val value: String) : CreateDeploymentUiAction
    data class ImageChanged(val value: String) : CreateDeploymentUiAction
    data class ReplicasChanged(val value: String) : CreateDeploymentUiAction
    data class ContainerPortChanged(val value: String) : CreateDeploymentUiAction
    data class ServiceTypeSelected(val serviceType: String) : CreateDeploymentUiAction
    data class ServicePortChanged(val value: String) : CreateDeploymentUiAction
    data class NamespaceSelected(val namespace: String) : CreateDeploymentUiAction
    data object PreviewSubmitted : CreateDeploymentUiAction
    data object BackToFormClicked : CreateDeploymentUiAction
    data object ApplySubmitted : CreateDeploymentUiAction
    data class ReviewedYamlChanged(val value: String) : CreateDeploymentUiAction
    data object DismissError : CreateDeploymentUiAction
    data object CreateNamespaceClicked : CreateDeploymentUiAction
    data object DismissCreateNamespaceClicked : CreateDeploymentUiAction
    data class NewNamespaceNameChanged(val value: String) : CreateDeploymentUiAction
    data object CreateNamespaceSubmitted : CreateDeploymentUiAction
    data object Reset : CreateDeploymentUiAction
}

sealed interface CreateDeploymentUiEffect {
    data class Created(val deploymentName: String) : CreateDeploymentUiEffect
    data object NamespaceCreated : CreateDeploymentUiEffect
}
