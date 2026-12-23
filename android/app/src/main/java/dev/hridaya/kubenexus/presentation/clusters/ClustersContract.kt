package dev.hridaya.kubenexus.presentation.clusters

import dev.hridaya.kubenexus.domain.model.Cluster
import dev.hridaya.kubenexus.domain.model.ClusterInfo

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
