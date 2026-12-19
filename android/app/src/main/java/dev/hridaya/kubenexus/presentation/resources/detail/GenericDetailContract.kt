package dev.hridaya.kubenexus.presentation.resources.detail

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
)

/** The key/value editor suits a kind with a `data` map; any other kind is edited as JSON. */
enum class EditMode { DataEntries, Manifest }

sealed interface GenericDetailUiAction {
    data object Refresh : GenericDetailUiAction
}
