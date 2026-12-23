package dev.hridaya.kubenexus.presentation.resources

import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.ui.icons.AppIcons

internal const val GATEWAY_API_GROUP = "gateway.networking.k8s.io"

internal data class GatewayKind(val title: String, val description: String, val icon: ImageVector)

/** The Gateway API kinds the app knows, in the order they are listed. */
internal val GATEWAY_KINDS = linkedMapOf(
    "GatewayClass" to GatewayKind(
        "GatewayClasses",
        "Kinds of Gateway the cluster offers",
        AppIcons.Outlined.Schema
    ),
    "Gateway" to GatewayKind(
        "Gateways",
        "Entry points for traffic into the cluster",
        AppIcons.Outlined.Router
    ),
    "ListenerSet" to GatewayKind(
        "ListenerSets",
        "Extra listeners for a Gateway",
        AppIcons.Outlined.Hearing
    ),
    "HTTPRoute" to GatewayKind(
        "HTTPRoutes",
        "HTTP and HTTPS routing into Services",
        AppIcons.Outlined.AltRoute
    ),
    "GRPCRoute" to GatewayKind(
        "GRPCRoutes",
        "gRPC routing into Services",
        AppIcons.Outlined.SwapHoriz
    ),
    "TLSRoute" to GatewayKind(
        "TLSRoutes",
        "TLS routing by server name",
        AppIcons.Outlined.EnhancedEncryption
    ),
    "TCPRoute" to GatewayKind("TCPRoutes", "TCP routing into Services", AppIcons.Outlined.Cable),
    "UDPRoute" to GatewayKind("UDPRoutes", "UDP routing into Services", AppIcons.Outlined.Send),
    "ReferenceGrant" to GatewayKind(
        "ReferenceGrants",
        "Allow references across namespaces",
        AppIcons.Outlined.Handshake
    ),
    "BackendTLSPolicy" to GatewayKind(
        "BackendTLSPolicies",
        "TLS from a Gateway to its backends",
        AppIcons.Outlined.Policy
    ),
)

val ResourcePresentation<*>.isGatewayApi: Boolean
    get() = kind.type.group == GATEWAY_API_GROUP

/**
 * The built-in groups, with the Gateway API kinds among [discovered] under Networking: the
 * project is Kubernetes' own, but a cluster only serves it once its CRDs are installed.
 */
fun ResourceCatalog.groupsWith(discovered: List<ResourcePresentation<*>>): List<ResourceGroup> {
    val order = GATEWAY_KINDS.keys.toList()
    val gateway = discovered
        .filter { it.isGatewayApi }
        .sortedBy { order.indexOf(it.kind.type.kind).takeIf { index -> index >= 0 } ?: order.size }
    return groups.map { group ->
        if (group.title == NETWORKING) group.copy(resources = group.resources + gateway) else group
    }
}

fun ResourceCatalog.allWith(discovered: List<ResourcePresentation<*>>): List<ResourcePresentation<*>> =
    groupsWith(discovered).flatMap { it.resources }
