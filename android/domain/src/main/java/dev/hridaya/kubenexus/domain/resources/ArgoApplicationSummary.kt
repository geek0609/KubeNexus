package dev.hridaya.kubenexus.domain.resources

/** Read-only summary of an Argo CD Application for list rendering. */
data class ArgoApplicationSummary(
    override val id: String,
    override val name: String,
    override val namespace: String,
    /** Null until Argo CD has first looked at the application. */
    val healthStatus: String?,
    /** Null until Argo CD has first looked at the application. */
    val syncStatus: String?,
    override val creationTimestampMillis: Long?,
) : KubeObjectSummary
