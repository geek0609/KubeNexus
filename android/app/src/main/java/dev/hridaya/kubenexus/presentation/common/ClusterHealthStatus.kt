package dev.hridaya.kubenexus.presentation.common

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.ClusterConnectionStatus
import dev.hridaya.kubenexus.domain.model.ClusterHealth

/** Connected only when the cluster answered and reports itself both live and ready. */
fun Result<ClusterHealth>.toConnectionStatus(): ClusterConnectionStatus =
    if (this is Result.Success && data.livez && data.readyz) {
        ClusterConnectionStatus.CONNECTED
    } else {
        ClusterConnectionStatus.DISCONNECTED
    }
