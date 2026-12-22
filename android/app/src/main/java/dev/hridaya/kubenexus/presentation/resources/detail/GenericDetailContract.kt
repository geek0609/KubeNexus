package dev.hridaya.kubenexus.presentation.resources.detail

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.K8sEventSummary
import dev.hridaya.kubenexus.domain.model.Pod
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails

data class GenericDetailUiState(
    val name: String,
    val namespace: String,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val details: GenericObjectDetails? = null,
    val errorMessage: String? = null,
    /** Set when a refresh failed but [details] from an earlier load are still shown. */
    val staleNotice: String? = null,
    /** Which editor to open, or null while that is unknown or the kind cannot be edited. */
    val editMode: EditMode? = null,
    /** Null while loading. */
    val events: Result<List<K8sEventSummary>>? = null,
    val offersPods: Boolean = false,
    /** Null until asked for and loaded. */
    val pods: Result<List<Pod>>? = null,
)

/** The key/value editor suits a kind with a `data` map; any other kind is edited as JSON. */
enum class EditMode { DataEntries, Manifest }

sealed interface GenericDetailUiAction {
    data object Refresh : GenericDetailUiAction
    data object LoadEvents : GenericDetailUiAction
    data object LoadPods : GenericDetailUiAction
}
