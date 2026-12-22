package dev.hridaya.kubenexus.presentation.services.detail

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.K8sEventSummary
import dev.hridaya.kubenexus.domain.model.Pod
import dev.hridaya.kubenexus.domain.model.ServiceDetails

data class ServiceDetailUiState(
    val serviceName: String,
    val namespace: String,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val service: ServiceDetails? = null,
    val errorMessage: String? = null,
    val staleNotice: String? = null,
    val showPortForwardDialog: Boolean = false,
    /** Null until asked for and loaded. */
    val pods: Result<List<Pod>>? = null,
    /** Null while loading. */
    val events: Result<List<K8sEventSummary>>? = null,
)

sealed interface ServiceDetailUiAction {
    data object Refresh : ServiceDetailUiAction
    data object LoadPods : ServiceDetailUiAction
    data object LoadEvents : ServiceDetailUiAction
    data class ShowPortForwardDialog(val show: Boolean) : ServiceDetailUiAction
}
