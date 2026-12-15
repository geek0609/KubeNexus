package dev.hridaya.kubenexus.presentation.pods.create

import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.domain.model.PodDraft
import dev.hridaya.kubenexus.domain.usecase.CreateNamespaceUseCase
import dev.hridaya.kubenexus.domain.usecase.CreatePodUseCase
import dev.hridaya.kubenexus.presentation.common.CreateFlowData
import dev.hridaya.kubenexus.presentation.common.CreateFlowViewModel

/** Guided Pod creation; the host supplies the cluster, starting namespace and known namespaces. */
@HiltViewModel(assistedFactory = CreatePodViewModel.Factory::class)
class CreatePodViewModel @AssistedInject constructor(
    @Assisted("clusterId") clusterId: String?,
    @Assisted("namespace") initialNamespace: String,
    @Assisted("availableNamespaces") initialAvailableNamespaces: List<String>,
    private val createPodUseCase: CreatePodUseCase,
    createNamespaceUseCase: CreateNamespaceUseCase,
    dispatcherProvider: DispatcherProvider,
) : CreateFlowViewModel<CreatePodUiState, CreatePodUiEffect>(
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
        ): CreatePodViewModel
    }

    fun onAction(action: CreatePodUiAction) {
        when (action) {
            is CreatePodUiAction.NameChanged -> reduceField { it.copy(name = action.value) }
            is CreatePodUiAction.NameChanged -> reduceField { it.copy(name = action.value) }
            is CreatePodUiAction.ImageChanged -> reduceField { it.copy(image = action.value) }
            is CreatePodUiAction.ContainerPortChanged -> reduceField { it.copy(containerPort = action.value) }
            is CreatePodUiAction.NamespaceSelected -> selectNamespace(action.namespace)
            is CreatePodUiAction.PreviewSubmitted -> preview()
            is CreatePodUiAction.BackToFormClicked -> backToForm()
            is CreatePodUiAction.ApplySubmitted -> applyReviewedYaml()
            is CreatePodUiAction.ReviewedYamlChanged -> changeReviewedYaml(action.value)
            is CreatePodUiAction.DismissError -> dismissError()
            is CreatePodUiAction.CreateNamespaceClicked -> openCreateNamespace()
            is CreatePodUiAction.DismissCreateNamespaceClicked -> dismissCreateNamespace()
            is CreatePodUiAction.NewNamespaceNameChanged -> changeNewNamespaceName(action.value)
            is CreatePodUiAction.CreateNamespaceSubmitted -> createNamespace()
            is CreatePodUiAction.Reset -> resetForm()
        }
    }

    override fun blank(flow: CreateFlowData) = CreatePodUiState(flow = flow)

    override fun fieldErrors(state: CreatePodUiState, includeRequired: Boolean) =
        draftWithErrors(state, includeRequired).second

    override fun previewYaml(state: CreatePodUiState) =
        createPodUseCase.previewYaml(draftWithErrors(state, includeRequired = true).first)

    override suspend fun create(clusterId: String?, manifestYaml: String) =
        createPodUseCase(clusterId, manifestYaml)

    override fun created(state: CreatePodUiState) = CreatePodUiEffect.Created(state.name)

    override val namespaceCreated = CreatePodUiEffect.NamespaceCreated
    override val applyErrorMessage = "Couldn't create the pod. Please try again in a moment."

    /** Parses the port safely; unparseable text becomes a field error instead of a crash. */
    private fun draftWithErrors(
        state: CreatePodUiState,
        includeRequired: Boolean = state.hasSubmitted,
    ): Pair<PodDraft, Map<String, String>> {
        val parsedContainerPort = state.containerPort.trim().toIntOrNull()
        val draft = PodDraft(
            name = state.name,
            namespace = state.namespace,
            image = state.image,
            containerPort = parsedContainerPort ?: PodDraft.DEFAULT_CONTAINER_PORT,
        )
        val allErrors = buildMap {
            if (state.containerPort.isNotBlank() && parsedContainerPort == null) {
                put("containerPort", "Container port must be a whole number")
            }
            if (parsedContainerPort == 0) {
                put("containerPort", "Container port must be between 1 and 65535")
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
                    else -> true
                }
            }
        }
        return draft to errors
    }
}
