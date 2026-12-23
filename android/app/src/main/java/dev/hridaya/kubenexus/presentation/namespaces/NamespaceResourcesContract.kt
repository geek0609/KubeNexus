package dev.hridaya.kubenexus.presentation.namespaces

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.K8sEventSummary
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow

/** The objects of one kind inside the namespace. */
data class NamespaceSection(
    val presentation: ResourcePresentation<*>,
    val rows: List<ResourceRow>,
)

data class NamespaceResourcesUiState(
    val namespace: String,
    /** Only the kinds that have objects in the namespace. */
    val sections: List<NamespaceSection> = emptyList(),
    val isLoaded: Boolean = false,
    val isSyncing: Boolean = false,
    /** Kinds that could not be refreshed; objects already listed, if any, are still shown. */
    val failedKinds: Int = 0,
    val view: NamespaceView = NamespaceView.Resources,
    /** Null while loading. */
    val events: Result<List<K8sEventSummary>>? = null,
    val warningsOnly: Boolean = false,
    val isLoadingEvents: Boolean = false,
) {
    val isLoading: Boolean
        get() = sections.isEmpty() && (!isLoaded || isSyncing)

    val isRefreshing: Boolean
        get() = isSyncing && sections.isNotEmpty()

    val objectCount: Int
        get() = sections.sumOf { it.rows.size }
}

enum class NamespaceView { Resources, Events }

sealed interface NamespaceResourcesUiAction {
    data object Refresh : NamespaceResourcesUiAction
    data class ShowView(val view: NamespaceView) : NamespaceResourcesUiAction
    data class ShowWarningsOnly(val warningsOnly: Boolean) : NamespaceResourcesUiAction
}
