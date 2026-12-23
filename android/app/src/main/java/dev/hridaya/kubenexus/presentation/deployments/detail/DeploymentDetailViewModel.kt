package dev.hridaya.kubenexus.presentation.deployments.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.resource.NamespaceScope
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.repository.ClusterRepository
import dev.hridaya.kubenexus.domain.repository.ResourceRepository
import dev.hridaya.kubenexus.domain.usecase.DeleteResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.ListResourcesUseCase
import dev.hridaya.kubenexus.domain.usecase.RestartDeploymentUseCase
import dev.hridaya.kubenexus.domain.usecase.ScaleDeploymentUseCase
import dev.hridaya.kubenexus.presentation.common.onReconnected
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Detail screen for one Deployment: fetches its live summary, describe details and
 * associated pods over the network.
 * Supports scaling, rolling restart, and deletion.
 */
@HiltViewModel(assistedFactory = DeploymentDetailViewModel.Factory::class)
class DeploymentDetailViewModel @AssistedInject constructor(
    @Assisted("deploymentName") val deploymentName: String,
    @Assisted("namespace") val namespace: String,
    private val clusterRepository: ClusterRepository,
    private val resourceRepository: ResourceRepository,
    private val listResources: ListResourcesUseCase,
    private val deleteResource: DeleteResourceUseCase,
    private val scaleDeploymentUseCase: ScaleDeploymentUseCase,
    private val restartDeploymentUseCase: RestartDeploymentUseCase,
    private val networkMonitor: NetworkMonitor,
    private val dispatcherProvider: DispatcherProvider,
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

    private var loadJob: Job? = null

    private val _effects = Channel<DeploymentDetailUiEffect>(Channel.BUFFERED)
    val effects: Flow<DeploymentDetailUiEffect> = _effects.receiveAsFlow()

    init {
        observeNetwork()
        load()
    }

    private fun observeNetwork() {
        viewModelScope.launch(dispatcherProvider.main) { networkMonitor.onReconnected(::load) }
    }

    fun onAction(action: DeploymentDetailUiAction) {
        when (action) {
            DeploymentDetailUiAction.Refresh -> load()
            DeploymentDetailUiAction.OpenScaleDialog -> {
                val currentDesired = _uiState.value.deployment?.desiredReplicas ?: 1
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
            DeploymentDetailUiAction.DismissMutationError -> {
                _uiState.update { it.copy(mutationErrorMessage = null) }
            }
        }
    }

    private fun load() {
        _uiState.update {
            it.copy(
                isRefreshing = it.deployment != null,
                isLoading = it.deployment == null,
                errorMessage = null,
            )
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch(dispatcherProvider.main) {
            val clusterId = clusterRepository.getActiveClusterStream().firstOrNull()?.id
            when (val result =
                resourceRepository.describe(clusterId, ResourceKinds.Deployments, namespace, deploymentName)) {
                is Result.Success -> {
                    _uiState.update { it.copy(isLoading = false, deployment = result.data) }
                    loadPodsForSelector(clusterId, result.data.selectorMatchLabels)
                }

                is Result.Error -> if (_uiState.value.deployment == null) {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = result.error.message)
                    }
                } else {
                    _effects.send(DeploymentDetailUiEffect.ShowSnackbar(STALE_REFRESH_MESSAGE))
                }
            }
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    private suspend fun loadPodsForSelector(clusterId: String?, selectorMap: Map<String, String>) {
        if (selectorMap.isEmpty()) {
            return
        }
        _uiState.update { it.copy(isPodsLoading = true, podsErrorMessage = null) }
        val podsResult = listResources(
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
            afterSuccess = ::load,
        ) { clusterId ->
            scaleDeploymentUseCase(clusterId, namespace, deploymentName, targetReplicas)
        }
    }

    private fun performRestart() {
        mutate(
            closeDialog = { it.copy(showRestartDialog = false) },
            successMessage = "Restarting \"$deploymentName\"",
            afterSuccess = ::load,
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

    /**
     * Runs one change to the deployment against the active cluster. A failure is shown on the
     * screen and as a snackbar; a success is announced, then [afterSuccess] runs.
     */
    private fun mutate(
        closeDialog: (DeploymentDetailUiState) -> DeploymentDetailUiState,
        successMessage: String,
        afterSuccess: suspend () -> Unit,
        call: suspend (clusterId: String?) -> Result<*>,
    ) {
        if (_uiState.value.isMutating) return
        _uiState.update { closeDialog(it).copy(isMutating = true, mutationErrorMessage = null) }
        viewModelScope.launch {
            val clusterId = clusterRepository.getActiveClusterStream().firstOrNull()?.id
            when (val result = call(clusterId)) {
                is Result.Success -> {
                    _uiState.update { it.copy(isMutating = false) }
                    _effects.send(DeploymentDetailUiEffect.ShowSnackbar(successMessage))
                    afterSuccess()
                }

                is Result.Error -> {
                    val message = result.error.message
                    _uiState.update { it.copy(isMutating = false, mutationErrorMessage = message) }
                    _effects.send(DeploymentDetailUiEffect.ShowSnackbar(message))
                }
            }
        }
    }

    private companion object {
        const val STALE_REFRESH_MESSAGE = "Couldn't refresh. Showing the last known state."
    }
}
