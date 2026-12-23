package dev.hridaya.kubenexus.presentation.home

import dev.hridaya.kubenexus.domain.model.Cluster
import dev.hridaya.kubenexus.domain.model.ClusterConnectionStatus
import dev.hridaya.kubenexus.domain.model.ClusterInfo
import dev.hridaya.kubenexus.presentation.common.ALL_NAMESPACES_FILTER

enum class ClusterTestStatus {
    IDLE,
    TESTING,
    HEALTHY,
    UNHEALTHY,
}

data class ErrorDialogData(val title: String, val errorMessage: String, val rawErrorTrace: String)

/** The Cluster information sheet for [cluster]: loading, then either [info] or [error]. */
data class ClusterInfoUiState(
    val cluster: Cluster,
    val isLoading: Boolean = true,
    val info: ClusterInfo? = null,
    val error: String? = null,
)

data class HomeUiState(
    val isLoading: Boolean = true,
    val isConnecting: Boolean = false,
    val isRefreshing: Boolean = false,
    val lastRefreshedAt: Long? = null,
    val clusterConnectionStatus: ClusterConnectionStatus = ClusterConnectionStatus.OFFLINE,
    val clusters: List<Cluster> = emptyList(),
    val activeCluster: Cluster? = null,
    val availableNamespaces: List<String> = listOf(ALL_NAMESPACES_FILTER),
    val showFabMenu: Boolean = false,
    val editingCluster: Cluster? = null,
    val clusterToDelete: Cluster? = null,
    val clusterInfo: ClusterInfoUiState? = null,
    val errorDialogData: ErrorDialogData? = null,
    val isOnline: Boolean = true,
    /** Live usage of the active cluster; empty when it cannot be read. */
    val usage: List<UsageStat> = emptyList(),
    val clusterTestStatuses: Map<String, ClusterTestStatus> = emptyMap(),
)

sealed interface HomeUiAction {
    data object RefreshWorkloads : HomeUiAction
    data object OpenFabMenu : HomeUiAction
    data object DismissFabMenu : HomeUiAction
    data class SelectClusterClicked(val clusterId: String) : HomeUiAction
    data class TestClusterConnectionClicked(val clusterId: String) : HomeUiAction
    data class RequestEditCluster(val cluster: Cluster) : HomeUiAction
    data object DismissEditCluster : HomeUiAction
    data class SaveClusterName(val clusterId: String, val newName: String) : HomeUiAction
    data class RequestDeleteCluster(val cluster: Cluster) : HomeUiAction
    data object DismissDeleteCluster : HomeUiAction
    data class ConfirmDeleteCluster(val clusterId: String) : HomeUiAction
    data class ShowClusterInfo(val cluster: Cluster) : HomeUiAction
    data object DismissClusterInfo : HomeUiAction
    data object ClearCachedData : HomeUiAction
    data object DismissErrorDialog : HomeUiAction
}

sealed interface HomeUiEffect {
    data class ShowMessage(val message: String) : HomeUiEffect
    data object NavigateToHome : HomeUiEffect
}
