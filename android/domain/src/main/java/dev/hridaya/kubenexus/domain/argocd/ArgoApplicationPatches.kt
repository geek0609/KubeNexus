package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.domain.resources.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.resources.DataObjectManifests.quoted

/** Builds the JSON merge patches that ask Argo CD's controller to act on an Application. */
object ArgoApplicationPatches {

    /** Argo CD removes the annotation once it has refreshed. */
    const val REFRESH = """{"metadata":{"annotations":{"argocd.argoproj.io/refresh":"normal"}}}"""

    /**
     * The operation `argocd app sync --core` starts. It names no source or revision, which makes
     * the controller use the ones in the spec, and does not prune. The resource version makes the
     * patch fail rather than merge into an operation someone else started meanwhile.
     */
    fun sync(application: ArgoApplicationDetails): String {
        val policy = application.syncPolicy
        val sync = listOfNotNull(
            "\"syncStrategy\":{\"hook\":{}}",
            policy.syncOptions.takeIf { it.isNotEmpty() }
                ?.joinToString(prefix = "\"syncOptions\":[", postfix = "]", separator = ",") { quoted(it) },
        )
        val operation = listOfNotNull(
            "\"initiatedBy\":{\"username\":\"KubeNexus\"}",
            "\"sync\":{${sync.joinToString(",")}}",
            policy.retry?.let { "\"retry\":$it" },
        )
        return "{\"metadata\":{\"resourceVersion\":${quoted(application.resourceVersion)}}," +
                "\"operation\":{${operation.joinToString(",")}}," +
                "\"status\":{\"operationState\":null}}"
    }
}
