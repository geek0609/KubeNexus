package dev.hridaya.kubenexus.domain.resources

/** The describe view of an Argo CD Application. */
data class ArgoApplicationDetails(
    /** What the application has in common with any other object, its spec and status included. */
    val manifest: GenericObjectDetails,
    val healthStatus: String?,
    val healthMessage: String?,
    val syncStatus: String?,
    val project: String?,
    val sources: List<ArgoSource>,
    val destination: ArgoDestination,
    val lastOperation: ArgoOperation?,
)

/** Where an application's manifests come from: a [path] in Git, or a Helm [chart]. */
data class ArgoSource(
    val repoUrl: String,
    val path: String?,
    val chart: String?,
    /** The name other sources use to refer to this one. */
    val ref: String?,
    /** Null means the latest. */
    val targetRevision: String?,
)

/** The cluster is given by [server] or by [clusterName], never both. */
data class ArgoDestination(
    val server: String?,
    val clusterName: String?,
    val namespace: String?,
)

data class ArgoOperation(
    val phase: String,
    val message: String?,
    val startedAtMillis: Long?,
    val finishedAtMillis: Long?,
)
