package dev.hridaya.kubenexus.domain.model

/** Cluster object a tunnel terminates on. */
enum class PortForwardTargetKind {
    Pod,
    Service,
}

/** Lifecycle of one globally-tracked port-forward tunnel. */
enum class PortForwardSessionStatus {
    /** Request accepted, waiting for the local listener. */
    STARTING,

    /** The local listener on 127.0.0.1 is accepting connections. */
    READY,

    /** The tunnel failed; [ActivePortForwardSession.message] carries the reason. */
    ERROR,

    /**
     * The tunnel is closed. After a user stop the row lingers only long enough to
     * undo it; one that died, or could not be restarted, keeps the reason in
     * [ActivePortForwardSession.message] and stays until dismissed.
     */
    STOPPED,
}

/**
 * Snapshot of one tunnel tracked by the PortForwardSessionManager.
 */
data class ActivePortForwardSession(
    val handleId: String,
    /** Cluster the tunnel was opened on, so it is only shown against that cluster's objects. */
    val clusterId: String? = null,
    val kind: PortForwardTargetKind = PortForwardTargetKind.Pod,
    val namespace: String,
    val targetName: String,
    val podName: String? = null,
    val localPort: Int,
    val remotePort: Int,
    val status: PortForwardSessionStatus = PortForwardSessionStatus.STARTING,
    val message: String? = null,
    /** Port dialed on the pod; a service's [remotePort] can map to a different one. */
    val podPort: Int = remotePort,
) {
    val isStopped: Boolean get() = status == PortForwardSessionStatus.STOPPED
    val isActive: Boolean get() = !isStopped

    /** Row headline, e.g. "default/nginx-7d9f". */
    val title: String get() = "$namespace/$targetName"

    /** Row subtitle, e.g. "127.0.0.1:8080 -> nginx-7d9f:80". */
    val endpointLabel: String
        get() {
            val remoteHost = podName?.takeIf { it.isNotBlank() } ?: targetName
            return "127.0.0.1:$localPort -> $remoteHost:$remotePort"
        }
}
