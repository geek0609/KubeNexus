package dev.hridaya.kubenexus.presentation.resources

import dev.hridaya.kubenexus.ui.icons.AppIcons

/**
 * Listed under Networking: the project is Kubernetes' own, but a cluster only serves it once its
 * CRDs are installed.
 */
internal val GATEWAY_API = KnownApi(
    group = "gateway.networking.k8s.io",
    title = NETWORKING,
    ownsGroup = true,
    kinds = linkedMapOf(
        "GatewayClass" to KnownKind(
            "GatewayClasses",
            "Kinds of Gateway the cluster offers",
            AppIcons.Outlined.Schema
        ),
        "Gateway" to KnownKind(
            "Gateways",
            "Entry points for traffic into the cluster",
            AppIcons.Outlined.Router
        ),
        "ListenerSet" to KnownKind(
            "ListenerSets",
            "Extra listeners for a Gateway",
            AppIcons.Outlined.Hearing
        ),
        "HTTPRoute" to KnownKind(
            "HTTPRoutes",
            "HTTP and HTTPS routing into Services",
            AppIcons.Outlined.AltRoute
        ),
        "GRPCRoute" to KnownKind(
            "GRPCRoutes",
            "gRPC routing into Services",
            AppIcons.Outlined.SwapHoriz
        ),
        "TLSRoute" to KnownKind(
            "TLSRoutes",
            "TLS routing by server name",
            AppIcons.Outlined.EnhancedEncryption
        ),
        "TCPRoute" to KnownKind("TCPRoutes", "TCP routing into Services", AppIcons.Outlined.Cable),
        "UDPRoute" to KnownKind("UDPRoutes", "UDP routing into Services", AppIcons.Outlined.Send),
        "ReferenceGrant" to KnownKind(
            "ReferenceGrants",
            "Allow references across namespaces",
            AppIcons.Outlined.Handshake
        ),
        "BackendTLSPolicy" to KnownKind(
            "BackendTLSPolicies",
            "TLS from a Gateway to its backends",
            AppIcons.Outlined.Policy
        ),
    ),
)
