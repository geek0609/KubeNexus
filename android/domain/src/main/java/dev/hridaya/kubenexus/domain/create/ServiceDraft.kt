package dev.hridaya.kubenexus.domain.create

import dev.hridaya.kubenexus.core.common.util.K8sNames
import dev.hridaya.kubenexus.core.common.util.renderK8sManifest
import dev.hridaya.kubenexus.domain.common.PORTS
import dev.hridaya.kubenexus.domain.common.choiceError
import dev.hridaya.kubenexus.domain.common.fieldErrors
import dev.hridaya.kubenexus.domain.common.nameError
import dev.hridaya.kubenexus.domain.common.namespaceError
import dev.hridaya.kubenexus.domain.common.numberError

/**
 * [selectorApp] picks the Pods to send traffic to by their `app` label, the one that Pods and
 * Deployments created in the app carry.
 */
data class ServiceDraft(
    override val name: String = "",
    override val namespace: String = K8sNames.DEFAULT_NAMESPACE,
    val selectorApp: String = "",
    val port: String = "",
    val targetPort: String = "",
    val serviceType: String = CLUSTER_IP,
) : CreateDraft {

    override val kind get() = "Service"

    override fun inNamespace(namespace: String) = copy(namespace = namespace)

    override fun validate(requireAll: Boolean) = fieldErrors(requireAll) {
        check("name", name, ::nameError)
        check("namespace", namespace, ::namespaceError)
        check("selectorApp", selectorApp, ::selectorError)
        check("port", port) { numberError("Port", it, PORTS) }
        check("targetPort", targetPort) { numberError("Target port", it, PORTS) }
        check("serviceType", serviceType) { choiceError("Type", it, TYPES) }
    }

    /** A label value, not a DNS name: "MyApp", "my_app" and "web.v2" are all valid. */
    private fun selectorError(app: String): String? = when {
        app.isBlank() -> "Selector is required"
        !K8sNames.isValidLabelValue(app) ->
            "Use up to ${K8sNames.MAX_LABEL_LENGTH} letters, numbers, '-', '_' or '.', " +
                    "starting and ending with a letter or number"

        else -> null
    }

    override fun manifest() = renderK8sManifest(
        mapOf(
            "apiVersion" to "v1",
            "kind" to kind,
            "metadata" to metadata(),
            "spec" to mapOf(
                "selector" to mapOf("app" to selectorApp),
                "type" to serviceType,
                "ports" to listOf(
                    mapOf("port" to number(port), "targetPort" to number(targetPort)),
                ),
            ),
        ),
    )

    companion object {
        const val CLUSTER_IP = "ClusterIP"
        const val NODE_PORT = "NodePort"
        val TYPES = listOf(CLUSTER_IP, NODE_PORT, "LoadBalancer")
    }
}
