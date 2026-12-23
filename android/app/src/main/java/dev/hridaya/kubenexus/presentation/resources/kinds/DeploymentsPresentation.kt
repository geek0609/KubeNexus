package dev.hridaya.kubenexus.presentation.resources.kinds

import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.domain.model.DeploymentSummary
import dev.hridaya.kubenexus.domain.model.resource.ResourceKind
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.RowDetail
import dev.hridaya.kubenexus.presentation.resources.shortImageName
import dev.hridaya.kubenexus.ui.icons.AppIcons

object DeploymentsPresentation : ResourcePresentation<DeploymentSummary> {

    override val kind: ResourceKind<DeploymentSummary, *> = ResourceKinds.Deployments
    override val title = "Deployments"
    override val description = "Declarative updates for Pods and ReplicaSets"
    override val icon: ImageVector = AppIcons.Outlined.Apps
    override val searchHint = "Search"
    override val hasLogs = true
    override val deletable = true
    override val deletedWith = "with all its pods"

    override fun row(item: DeploymentSummary): ResourceRow {
        val readiness = "${item.readyReplicas}/${item.desiredReplicas}"
        val health =
            DeploymentHealth.of(item.desiredReplicas, item.readyReplicas, item.availableReplicas)
        return ResourceRow(
            id = item.id,
            name = item.name,
            namespace = item.namespace,
            status = health.tone,
            statusLabel = health.label,
            details = listOf(RowDetail("$readiness ready")) + item.images.map { image ->
                RowDetail(shortImageName(image), monospace = true, spokenText = image)
            },
            createdAtMillis = item.creationTimestampMillis,
            searchTerms = item.images + readiness,
        )
    }
}

enum class DeploymentHealth(val label: String, val tone: StatusTone) {
    Healthy("Healthy", StatusTone.Healthy),
    Degraded("Degraded", StatusTone.Warning),
    Unhealthy("Unhealthy", StatusTone.Failed),
    ScaledDown("Scaled to zero", StatusTone.Unknown);

    companion object {
        fun of(desired: Int, ready: Int, available: Int): DeploymentHealth = when {
            desired <= 0 -> ScaledDown
            ready >= desired && available >= desired -> Healthy
            ready > 0 -> Degraded
            else -> Unhealthy
        }
    }
}
