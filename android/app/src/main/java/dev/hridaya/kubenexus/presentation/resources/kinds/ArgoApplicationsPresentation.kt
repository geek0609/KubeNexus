package dev.hridaya.kubenexus.presentation.resources.kinds

import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.domain.resources.ArgoApplicationSummary
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.ui.icons.AppIcons

object ArgoApplicationsPresentation : ResourcePresentation<ArgoApplicationSummary> {

    override val kind: ResourceKind<ArgoApplicationSummary, *> = ResourceKinds.ArgoApplications
    override val title = "Applications"
    override val description = "Kept in sync from Git or Helm"
    override val icon: ImageVector = AppIcons.Outlined.Sync
    override val creatable = false

    override fun row(item: ArgoApplicationSummary): ResourceRow {
        val health = ArgoHealth.of(item.healthStatus)
        val sync = ArgoSync.of(item.syncStatus)
        return ResourceRow(
            id = item.id,
            name = item.name,
            namespace = item.namespace,
            status = health.tone,
            statusLabel = health.label,
            badge = sync.label,
            createdAtMillis = item.creationTimestampMillis,
            searchTerms = listOf(health.label, sync.label, sync.status),
        )
    }
}

/** Argo CD's health statuses, named as it names them. */
enum class ArgoHealth(val label: String, val tone: StatusTone) {
    Healthy("Healthy", StatusTone.Healthy),
    Progressing("Progressing", StatusTone.Pending),
    Degraded("Degraded", StatusTone.Failed),
    Missing("Missing", StatusTone.Warning),
    Suspended("Suspended", StatusTone.Unknown),
    Unknown("Health unknown", StatusTone.Unknown);

    companion object {
        fun of(status: String?): ArgoHealth = entries.find { it.name == status } ?: Unknown
    }
}

enum class ArgoSync(val status: String, val label: String) {
    Synced("Synced", "Synced"),
    OutOfSync("OutOfSync", "Out of sync"),
    Unknown("Unknown", "Sync unknown");

    companion object {
        fun of(status: String?): ArgoSync = entries.find { it.status == status } ?: Unknown
    }
}
