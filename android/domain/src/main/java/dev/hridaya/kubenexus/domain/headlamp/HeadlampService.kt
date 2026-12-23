package dev.hridaya.kubenexus.domain.headlamp

/** A Service on [clusterId] that serves the Headlamp web UI on [port]. */
data class HeadlampService(
    val clusterId: String,
    val namespace: String,
    val name: String,
    val port: Int,
)
