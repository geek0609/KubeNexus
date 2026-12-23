package dev.hridaya.kubenexus.domain.model

/** One container of a pod. A null [container] means the pod's default one. */
data class ContainerRef(
    val namespace: String,
    val podName: String,
    val container: String?,
)
