package dev.hridaya.kubenexus.presentation.common

private val SYSTEM_PREFIXES = listOf("kube-", "gke-", "openshift-")
private val SYSTEM_NAMES = setOf("openshift", "istio-system")

/** Namespaces the platform creates (`kube-system`, `gke-*`, `openshift-*`, ...), hidden from pickers by default. */
fun isSystemNamespace(namespace: String): Boolean =
    namespace in SYSTEM_NAMES || SYSTEM_PREFIXES.any(namespace::startsWith)
