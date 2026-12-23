package dev.hridaya.kubenexus.presentation.resources.kinds

import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.domain.resources.ServiceSummary
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.RowDetail
import dev.hridaya.kubenexus.ui.icons.AppIcons

object ServicesPresentation : ResourcePresentation<ServiceSummary> {

    override val kind: ResourceKind<ServiceSummary, *> = ResourceKinds.Services
    override val title = "Services"
    override val description = "Stable network endpoints for Pods"
    override val icon: ImageVector = AppIcons.Outlined.Dns
    override val searchHint = "Search"

    override fun row(item: ServiceSummary) = ResourceRow(
        id = item.id,
        name = item.name,
        namespace = item.namespace,
        badge = item.type,
        details = listOfNotNull(
            RowDetail(item.clusterIP.ifBlank { "None" }, label = "IP:", monospace = true),
            item.ports.takeIf { it.isNotEmpty() }?.let { RowDetail(portsSummary(it)) },
        ),
        createdAtMillis = item.creationTimestampMillis,
        searchTerms = listOf(item.type, item.clusterIP),
    )

    /** Compact one-line breakdown, e.g. "80:8080/TCP, 443/TCP, 9090:metrics/TCP". */
    private fun portsSummary(ports: List<ServicePortDetail>): String =
        ports.joinToString(separator = ", ") { port ->
            val target = port.targetPortName ?: port.targetPort
            val mapping = if (target == port.port) "${port.port}" else "${port.port}:$target"
            "$mapping/${port.protocol}"
        }
}
