package dev.hridaya.kubenexus.domain.namespaces

/** A cluster namespace. */
data class Namespace(
    val name: String,
    val status: String = "Active",
)
