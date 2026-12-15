package dev.hridaya.kubenexus.presentation.deployments.create

import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.domain.model.DeploymentDraft
import dev.hridaya.kubenexus.domain.usecase.CreateDeploymentUseCase
import dev.hridaya.kubenexus.domain.usecase.CreateNamespaceUseCase
import dev.hridaya.kubenexus.presentation.common.CreateFlowData
import dev.hridaya.kubenexus.presentation.common.CreateFlowViewModel

/** Guided Deployment creation; the host supplies the cluster, starting namespace and known namespaces. */
@HiltViewModel(assistedFactory = CreateDeploymentViewModel.Factory::class)
class CreateDeploymentViewModel @AssistedInject constructor(
    @Assisted("clusterId") clusterId: String?,
    @Assisted("namespace") initialNamespace: String,
    @Assisted("availableNamespaces") initialAvailableNamespaces: List<String>,
    private val createDeploymentUseCase: CreateDeploymentUseCase,
    createNamespaceUseCase: CreateNamespaceUseCase,
    dispatcherProvider: DispatcherProvider,
) : CreateFlowViewModel<CreateDeploymentUiState, CreateDeploymentUiEffect>(
    clusterId,
    initialNamespace,
    initialAvailableNamespaces,
    createNamespaceUseCase,
    dispatcherProvider,
) {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("clusterId") clusterId: String?,
            @Assisted("namespace") namespace: String,
            @Assisted("availableNamespaces") availableNamespaces: List<String>,
        ): CreateDeploymentViewModel
    }

    fun onAction(action: CreateDeploymentUiAction) {
        when (action) {
            is CreateDeploymentUiAction.NameChanged -> reduceField { it.copy(name = action.value) }
            is CreateDeploymentUiAction.NameChanged -> reduceField { it.copy(name = action.value) }
            is CreateDeploymentUiAction.ImageChanged -> reduceField { it.copy(image = action.value) }
            is CreateDeploymentUiAction.ReplicasChanged -> reduceField { it.copy(replicas = action.value) }
            is CreateDeploymentUiAction.ContainerPortChanged -> reduceField { it.copy(containerPort = action.value) }
            is CreateDeploymentUiAction.ServiceTypeSelected -> reduceField { it.copy(serviceType = action.serviceType) }
            is CreateDeploymentUiAction.ServicePortChanged -> reduceField { it.copy(servicePort = action.value) }
            is CreateDeploymentUiAction.NamespaceSelected -> selectNamespace(action.namespace)
            is CreateDeploymentUiAction.PreviewSubmitted -> preview()
            is CreateDeploymentUiAction.BackToFormClicked -> backToForm()
            is CreateDeploymentUiAction.ApplySubmitted -> applyReviewedYaml()
            is CreateDeploymentUiAction.ReviewedYamlChanged -> changeReviewedYaml(action.value)
            is CreateDeploymentUiAction.DismissError -> dismissError()
            is CreateDeploymentUiAction.CreateNamespaceClicked -> openCreateNamespace()
            is CreateDeploymentUiAction.DismissCreateNamespaceClicked -> dismissCreateNamespace()
            is CreateDeploymentUiAction.NewNamespaceNameChanged -> changeNewNamespaceName(action.value)
            is CreateDeploymentUiAction.CreateNamespaceSubmitted -> createNamespace()
            is CreateDeploymentUiAction.Reset -> resetForm()
        }
    }

    override fun blank(flow: CreateFlowData) = CreateDeploymentUiState(flow = flow)

    override fun fieldErrors(state: CreateDeploymentUiState, includeRequired: Boolean) =
        draftWithErrors(state, includeRequired).second

    override fun previewYaml(state: CreateDeploymentUiState) =
        createDeploymentUseCase.previewYaml(draftWithErrors(state, includeRequired = true).first)

    override suspend fun create(clusterId: String?, manifestYaml: String) =
        createDeploymentUseCase(clusterId, manifestYaml)

    override fun created(state: CreateDeploymentUiState) = CreateDeploymentUiEffect.Created(state.name)

    override val namespaceCreated = CreateDeploymentUiEffect.NamespaceCreated
    override val applyErrorMessage = "Couldn't create the deployment. Please try again in a moment."

    /** Parses replicas/port safely; unparseable text becomes a field error instead of a crash. */
    private fun draftWithErrors(
        state: CreateDeploymentUiState,
        includeRequired: Boolean = state.hasSubmitted,
    ): Pair<DeploymentDraft, Map<String, String>> {
        val parsedReplicas = state.replicas.trim().toIntOrNull()
        val parsedContainerPort = state.containerPort.trim().toIntOrNull()
        val parsedServicePort = state.servicePort.trim().toIntOrNull()
        val draft = DeploymentDraft(
            name = state.name,
            namespace = state.namespace,
            image = state.image,
            replicas = parsedReplicas ?: DeploymentDraft.DEFAULT_REPLICAS,
            containerPort = parsedContainerPort ?: DeploymentDraft.DEFAULT_CONTAINER_PORT,
            serviceType = state.serviceType,
            servicePort = parsedServicePort ?: DeploymentDraft.DEFAULT_SERVICE_PORT,
        )
        val needsServicePort = state.serviceType != DeploymentDraft.SERVICE_TYPE_NONE
        val allErrors = buildMap {
            when {
                state.replicas.isBlank() -> put("replicas", "Replicas is required")
                parsedReplicas == null -> put("replicas", "Replicas must be a whole number")
            }
            when {
                state.containerPort.isBlank() -> put("containerPort", "Port is required")
                parsedContainerPort == null -> put("containerPort", "Port must be a whole number")
            }
            when {
                !needsServicePort -> Unit
                state.servicePort.isBlank() -> put("servicePort", "Service port is required")
                parsedServicePort == null -> put(
                    "servicePort",
                    "Service port must be a whole number"
                )
            }
            putAll(draft.validate())
        }
        val errors = if (includeRequired) {
            allErrors
        } else {
            allErrors.filter { (field, _) ->
                when (field) {
                    "name" -> state.name.isNotBlank()
                    "image" -> state.image.isNotBlank()
                    "namespace" -> state.namespace.isNotBlank()
                    "replicas" -> state.replicas.isNotBlank()
                    "containerPort" -> state.containerPort.isNotBlank()
                    "servicePort" -> state.servicePort.isNotBlank()
                    else -> true
                }
            }
        }
        return draft to errors
    }
}
