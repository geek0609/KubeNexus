package dev.hridaya.kubenexus.presentation.common



/** The namespace filter chip that lists every namespace. Always offered first. */
const val ALL_NAMESPACES_FILTER = "All Namespaces"

/** The chips for a namespace filter: [ALL_NAMESPACES_FILTER] followed by [namespaces]. */
fun namespaceFilterOptions(namespaces: List<String>): List<String> =
    listOf(ALL_NAMESPACES_FILTER) + namespaces.filter { it.isNotBlank() && it != ALL_NAMESPACES_FILTER }
        .distinct()

fun isAllNamespaces(filter: String): Boolean =
    filter.isBlank() || filter.equals(ALL_NAMESPACES_FILTER, ignoreCase = true)

private val SYSTEM_PREFIXES = listOf("kube-", "gke-", "openshift-")
private val SYSTEM_NAMES = setOf("openshift", "istio-system")

/** Namespaces the platform creates (`kube-system`, `gke-*`, `openshift-*`, ...), hidden from pickers by default. */
fun isSystemNamespace(namespace: String): Boolean =
    namespace in SYSTEM_NAMES || SYSTEM_PREFIXES.any(namespace::startsWith)
