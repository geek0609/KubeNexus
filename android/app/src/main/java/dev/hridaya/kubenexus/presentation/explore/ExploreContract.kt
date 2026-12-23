package dev.hridaya.kubenexus.presentation.explore

import dev.hridaya.kubenexus.domain.model.APIResource
import dev.hridaya.kubenexus.domain.model.Cluster
import dev.hridaya.kubenexus.domain.model.ResourceExplain
import dev.hridaya.kubenexus.domain.model.ResourceField

/** The filter chips above the resource list. */
enum class ExploreCategory(val label: String, val matches: (APIResource) -> Boolean) {
    All("All", { true }),
    Namespaced("Namespaced", { it.namespaced }),
    Cluster("Cluster", { !it.namespaced }),
    Core("Core (v1)", { it.group.isEmpty() || it.groupVersion == "v1" }),
    Apps("Apps", { it.group.equals("apps", ignoreCase = true) }),
    Batch("Batch", { it.group.equals("batch", ignoreCase = true) }),
    Networking("Networking", { it.group.contains("networking", ignoreCase = true) }),
}

data class ExploreUiState(
    val resources: List<APIResource> = emptyList(),
    val filteredResources: List<APIResource> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: ExploreCategory = ExploreCategory.All,
    val pagedResources: List<APIResource> = emptyList(),
    val currentPage: Int = 1,
    val pageSize: Int = 30,
    val hasMorePages: Boolean = false,
    /** Matches for [searchQuery] across every resource, whatever the selected category. */
    val searchResults: List<APIResource> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val activeCluster: Cluster? = null,
    val selectedResource: APIResource? = null,
    val explainDetails: ResourceExplain? = null,
    val fieldSearchQuery: String = "",
    val filteredFields: List<ResourceField> = emptyList(),
    val isLoadingExplain: Boolean = false,
    val explainError: String? = null,
    val errorMessage: String? = null,
    val lastRefreshedAt: Long? = null,
)

sealed interface ExploreUiAction {
    data class UpdateSearchQuery(val query: String) : ExploreUiAction
    data class SelectCategory(val category: ExploreCategory) : ExploreUiAction
    data object LoadNextPage : ExploreUiAction
    data object Refresh : ExploreUiAction
    data class SelectResource(val resource: APIResource) : ExploreUiAction
    data object DismissExplain : ExploreUiAction
    data class UpdateFieldSearchQuery(val query: String) : ExploreUiAction
    data class RetryExplain(val resource: APIResource) : ExploreUiAction
    data class CopyText(val text: String, val label: String) : ExploreUiAction
}


sealed interface ExploreUiEvent {
    data class ShowMessage(val message: String) : ExploreUiEvent
    data class CopyToClipboard(val text: String, val label: String) : ExploreUiEvent
}
