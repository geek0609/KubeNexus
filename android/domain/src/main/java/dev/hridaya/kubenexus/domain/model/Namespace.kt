package dev.hridaya.kubenexus.domain.model

/** A cluster namespace. */
data class Namespace(
    val name: String,
    val status: String = "Active",
)
