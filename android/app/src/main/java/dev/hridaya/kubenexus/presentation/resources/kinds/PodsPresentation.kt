package dev.hridaya.kubenexus.presentation.resources.kinds

import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.domain.model.Pod
import dev.hridaya.kubenexus.domain.model.PodStatus
import dev.hridaya.kubenexus.domain.model.resource.ResourceKind
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.RowDetail
import dev.hridaya.kubenexus.ui.icons.AppIcons

object PodsPresentation : ResourcePresentation<Pod> {

    override val kind: ResourceKind<Pod, *> = ResourceKinds.Pods
    override val title = "Pods"
    override val description = "Container instances and workload state"
    override val icon: ImageVector = AppIcons.Outlined.Layers
    override val searchHint = "Search"
    override val hasLogs = true
    override val deletable = true

    override fun row(item: Pod): ResourceRow {
        val tone = item.status.tone(allReady = item.allContainersReady)
        return ResourceRow(
            id = item.id,
            name = item.name,
            namespace = item.namespace,
            status = tone,
            statusLabel = if (item.status == PodStatus.RUNNING && tone == StatusTone.Warning) "Running, not ready" else item.status.label,
            details = listOfNotNull(
                RowDetail("${item.readyContainers}/${item.totalContainers} ready • ${item.restarts} restarts"),
                item.ip?.let { RowDetail(it, label = "IP:", monospace = true) },
            ),
            createdAtMillis = item.creationTimestampMillis,
            searchTerms = listOfNotNull(item.ip, item.node, item.status.label),
        )
    }
}

val PodStatus.label: String
    get() = when (this) {
        PodStatus.RUNNING -> "Running"
        PodStatus.PENDING -> "Pending"
        PodStatus.COMPLETED -> "Completed"
        PodStatus.FAILED -> "Failed"
        PodStatus.CRASH_LOOP -> "CrashLoopBackOff"
        PodStatus.UNKNOWN -> "Unknown"
    }

/** A running pod is only healthy once [allReady]; one that keeps crashing is a warning. */
fun PodStatus.tone(allReady: Boolean): StatusTone = when (this) {
    PodStatus.RUNNING -> if (allReady) StatusTone.Healthy else StatusTone.Warning
    PodStatus.CRASH_LOOP -> StatusTone.Warning
    PodStatus.PENDING -> StatusTone.Pending
    PodStatus.COMPLETED -> StatusTone.Completed
    PodStatus.FAILED -> StatusTone.Failed
    PodStatus.UNKNOWN -> StatusTone.Unknown
}
