package dev.hridaya.kubenexus.presentation.services.create

import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.domain.model.ServiceDraft
import dev.hridaya.kubenexus.domain.usecase.CreateNamespaceUseCase
import dev.hridaya.kubenexus.domain.usecase.CreateServiceUseCase
import dev.hridaya.kubenexus.presentation.common.CreateFlowData
import dev.hridaya.kubenexus.presentation.common.CreateFlowViewModel

/** Guided Service creation; the host supplies the cluster, starting namespace and known namespaces. */
@HiltViewModel(assistedFactory = CreateServiceViewModel.Factory::class)
class CreateServiceViewModel @AssistedInject constructor(
    @Assisted("clusterId") clusterId: String?,
    @Assisted("namespace") initialNamespace: String,
    @Assisted("availableNamespaces") initialAvailableNamespaces: List<String>,
    private val createServiceUseCase: CreateServiceUseCase,
    createNamespaceUseCase: CreateNamespaceUseCase,
    dispatcherProvider: DispatcherProvider,
) : CreateFlowViewModel<CreateServiceUiState, CreateServiceUiEffect>(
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
        ): CreateServiceViewModel
    }

    fun onAction(action: CreateServiceUiAction) {
        when (action) {
            is CreateServiceUiAction.NameChanged -> reduceField { it.copy(name = action.value) }
            is CreateServiceUiAction.NameChanged -> reduceField { it.copy(name = action.value) }
            is CreateServiceUiAction.SelectorAppChanged -> reduceField { it.copy(selectorApp = action.value) }
            is CreateServiceUiAction.PortChanged -> reduceField { it.copy(port = action.value) }
            is CreateServiceUiAction.TargetPortChanged -> reduceField { it.copy(targetPort = action.value) }
            is CreateServiceUiAction.ServiceTypeSelected -> reduceField { it.copy(serviceType = action.value) }
            is CreateServiceUiAction.NamespaceSelected -> selectNamespace(action.namespace)
            is CreateServiceUiAction.PreviewSubmitted -> preview()
            is CreateServiceUiAction.BackToFormClicked -> backToForm()
            is CreateServiceUiAction.ApplySubmitted -> applyReviewedYaml()
            is CreateServiceUiAction.ReviewedYamlChanged -> changeReviewedYaml(action.value)
            is CreateServiceUiAction.DismissError -> dismissError()
            is CreateServiceUiAction.CreateNamespaceClicked -> openCreateNamespace()
            is CreateServiceUiAction.DismissCreateNamespaceClicked -> dismissCreateNamespace()
            is CreateServiceUiAction.NewNamespaceNameChanged -> changeNewNamespaceName(action.value)
            is CreateServiceUiAction.CreateNamespaceSubmitted -> createNamespace()
            is CreateServiceUiAction.Reset -> resetForm()
        }
    }

    override fun blank(flow: CreateFlowData) = CreateServiceUiState(flow = flow)

    override fun fieldErrors(state: CreateServiceUiState, includeRequired: Boolean) =
        draftWithErrors(state, includeRequired).second

    override fun previewYaml(state: CreateServiceUiState) =
        createServiceUseCase.previewYaml(draftWithErrors(state, includeRequired = true).first)

    override suspend fun create(clusterId: String?, manifestYaml: String) =
        createServiceUseCase(clusterId, manifestYaml)

    override fun created(state: CreateServiceUiState) = CreateServiceUiEffect.Created(state.name)

    override val namespaceCreated = CreateServiceUiEffect.NamespaceCreated
    override val applyErrorMessage = "Couldn't create the service. Please try again in a moment."

    /** Parses the ports safely; unparseable text becomes field errors instead of a crash. */
    private fun draftWithErrors(
        state: CreateServiceUiState,
        includeRequired: Boolean = state.hasSubmitted,
    ): Pair<ServiceDraft, Map<String, String>> {
        val parsedPort = state.port.trim().toIntOrNull()
        val parsedTargetPort = state.targetPort.trim().toIntOrNull()
        val draft = ServiceDraft(
            name = state.name,
            namespace = state.namespace,
            selectorApp = state.selectorApp,
            port = parsedPort ?: ServiceDraft.DEFAULT_PORT,
            targetPort = parsedTargetPort ?: ServiceDraft.DEFAULT_PORT,
            serviceType = state.serviceType,
        )
        val allErrors = buildMap {
            if (state.port.isNotBlank() && parsedPort == null) {
                put("port", "Port must be a whole number")
            }
            if (state.targetPort.isNotBlank() && parsedTargetPort == null) {
                put("targetPort", "Target port must be a whole number")
            }
            putAll(draft.validate())
        }
        val errors = if (includeRequired) {
            allErrors
        } else {
            allErrors.filter { (field, _) ->
                when (field) {
                    "name" -> state.name.isNotBlank()
                    "selectorApp" -> state.selectorApp.isNotBlank()
                    "namespace" -> state.namespace.isNotBlank()
                    "port" -> state.port.isNotBlank()
                    "targetPort" -> state.targetPort.isNotBlank()
                    else -> true
                }
            }
        }
        return draft to errors
    }
}
