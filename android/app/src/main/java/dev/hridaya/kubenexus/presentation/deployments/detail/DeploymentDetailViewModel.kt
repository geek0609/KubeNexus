package dev.hridaya.kubenexus.presentation.deployments.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.model.resource.NamespaceScope
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.repository.ResourceRepository
import dev.hridaya.kubenexus.domain.usecase.DeleteResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.RestartDeploymentUseCase
import dev.hridaya.kubenexus.domain.usecase.ScaleDeploymentUseCase
import dev.hridaya.kubenexus.presentation.resources.detail.DetailLoaders
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Detail screen for one Deployment and its pods, from where it is scaled, restarted or deleted. */
@HiltViewModel(assistedFactory = DeploymentDetailViewModel.Factory::class)
class DeploymentDetailViewModel @AssistedInject constructor(
    @Assisted("deploymentName") val deploymentName: String,
    @Assisted("namespace") val namespace: String,
    private val activeCluster: ActiveCluster,
    detailLoaders: DetailLoaders,
    private val resourceRepository: ResourceRepository,
    private val deleteResource: DeleteResourceUseCase,
    private val scaleDeploymentUseCase: ScaleDeploymentUseCase,
    private val restartDeploymentUseCase: RestartDeploymentUseCase,
    dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("deploymentName") deploymentName: String,
            @Assisted("namespace") namespace: String,
        ): DeploymentDetailViewModel
    }

    private val _uiState = MutableStateFlow(
        DeploymentDetailUiState(
            deploymentName = deploymentName,
            namespace = namespace,
        ),
    )
    val uiState: StateFlow<DeploymentDetailUiState> = _uiState.asStateFlow()

    private val deployment = detailLoaders.create(
        scope = viewModelScope,
        kind = ResourceKinds.Deployments,
        namespace = namespace,
        name = deploymentName,
    ) { clusterId, details -> loadPodsForSelector(clusterId, details.selectorMatchLabels) }

    private val _effects = Channel<DeploymentDetailUiEffect>(Channel.BUFFERED)
    val effects: Flow<DeploymentDetailUiEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch(dispatcherProvider.main) {
            deployment.state.collect { detail -> _uiState.update { it.copy(detail = detail) } }
        }
        deployment.load()
    }

    fun onAction(action: DeploymentDetailUiAction) {
        when (action) {
            DeploymentDetailUiAction.Refresh -> deployment.load()
            DeploymentDetailUiAction.OpenScaleDialog -> {
                val currentDesired = _uiState.value.detail.details?.desiredReplicas ?: 1
                _uiState.update { it.copy(showScaleDialog = true, scaleInput = currentDesired) }
            }

            DeploymentDetailUiAction.DismissScaleDialog -> {
                _uiState.update { it.copy(showScaleDialog = false) }
            }

            is DeploymentDetailUiAction.ScaleInputChanged -> {
                _uiState.update { it.copy(scaleInput = action.replicas) }
            }

            DeploymentDetailUiAction.ConfirmScale -> performScale()
            DeploymentDetailUiAction.OpenRestartDialog -> {
                _uiState.update { it.copy(showRestartDialog = true) }
            }

            DeploymentDetailUiAction.DismissRestartDialog -> {
                _uiState.update { it.copy(showRestartDialog = false) }
            }

            DeploymentDetailUiAction.ConfirmRestart -> performRestart()
            DeploymentDetailUiAction.OpenDeleteDialog -> {
                _uiState.update { it.copy(showDeleteDialog = true) }
            }

            DeploymentDetailUiAction.DismissDeleteDialog -> {
                _uiState.update { it.copy(showDeleteDialog = false) }
            }

            DeploymentDetailUiAction.ConfirmDelete -> performDelete()
        }
    }

    private suspend fun loadPodsForSelector(clusterId: String?, selectorMap: Map<String, String>) {
        if (selectorMap.isEmpty()) {
            return
        }
        _uiState.update { it.copy(isPodsLoading = true, podsErrorMessage = null) }
        val podsResult = resourceRepository.list(
            clusterId = clusterId,
            kind = ResourceKinds.Pods,
            scope = NamespaceScope.Only(namespace),
            matchLabels = selectorMap,
        )
        when (podsResult) {
            is Result.Success -> _uiState.update {
                it.copy(
                    isPodsLoading = false,
                    associatedPods = podsResult.data,
                    podsErrorMessage = null
                )
            }

            is Result.Error -> _uiState.update {
                it.copy(isPodsLoading = false, podsErrorMessage = podsResult.error.message)
            }
        }
    }

    private fun performScale() {
        val targetReplicas = _uiState.value.scaleInput
        mutate(
            closeDialog = { it.copy(showScaleDialog = false) },
            successMessage = "Scaled \"$deploymentName\" to $targetReplicas replicas",
            afterSuccess = deployment::load,
        ) { clusterId ->
            scaleDeploymentUseCase(clusterId, namespace, deploymentName, targetReplicas)
        }
    }

    private fun performRestart() {
        mutate(
            closeDialog = { it.copy(showRestartDialog = false) },
            successMessage = "Restarting \"$deploymentName\"",
            afterSuccess = deployment::load,
        ) { clusterId ->
            restartDeploymentUseCase(clusterId, namespace, deploymentName)
        }
    }

    private fun performDelete() {
        mutate(
            closeDialog = { it.copy(showDeleteDialog = false) },
            successMessage = "Deleted deployment \"$deploymentName\"",
            afterSuccess = { _effects.send(DeploymentDetailUiEffect.NavigateBack) },
        ) { clusterId ->
            deleteResource(clusterId, ResourceKinds.Deployments, namespace, deploymentName)
        }
    }

    /** Runs one change to the deployment, says how it went and, on success, runs [afterSuccess]. */
    private fun mutate(
        closeDialog: (DeploymentDetailUiState) -> DeploymentDetailUiState,
        successMessage: String,
        afterSuccess: suspend () -> Unit,
        call: suspend (clusterId: String?) -> Result<*>,
    ) {
        if (_uiState.value.isMutating) return
        _uiState.update { closeDialog(it).copy(isMutating = true) }
        viewModelScope.launch {
            val result = call(activeCluster.id())
            _uiState.update { it.copy(isMutating = false) }
            when (result) {
                is Result.Success -> {
                    _effects.send(DeploymentDetailUiEffect.ShowSnackbar(successMessage))
                    afterSuccess()
                }

                is Result.Error ->
                    _effects.send(DeploymentDetailUiEffect.ShowSnackbar(result.error.message))
            }
        }
    }
}
