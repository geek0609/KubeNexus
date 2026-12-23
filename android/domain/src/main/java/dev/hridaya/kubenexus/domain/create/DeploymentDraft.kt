package dev.hridaya.kubenexus.domain.create

import dev.hridaya.kubenexus.core.common.util.K8sNames
import dev.hridaya.kubenexus.core.common.util.renderK8sManifest
import dev.hridaya.kubenexus.domain.common.PORTS
import dev.hridaya.kubenexus.domain.common.choiceError
import dev.hridaya.kubenexus.domain.common.fieldErrors
import dev.hridaya.kubenexus.domain.common.imageError
import dev.hridaya.kubenexus.domain.common.nameError
import dev.hridaya.kubenexus.domain.common.namespaceError
import dev.hridaya.kubenexus.domain.common.numberError

/** A Deployment of one container, with a Service of the same name if [hasService]. */
data class DeploymentDraft(
    override val name: String = "",
    override val namespace: String = K8sNames.DEFAULT_NAMESPACE,
    val image: String = "",
    val replicas: String = "1",
    val containerPort: String = "80",
    val serviceType: String = NO_SERVICE,
    val servicePort: String = "80",
) : CreateDraft {

    override val kind get() = "Deployment"

    val hasService get() = serviceType != NO_SERVICE

    override fun inNamespace(namespace: String) = copy(namespace = namespace)

    override fun validate(requireAll: Boolean) = fieldErrors(requireAll) {
        check("name", name, ::nameError)
        check("namespace", namespace, ::namespaceError)
        check("image", image, ::imageError)
        check("replicas", replicas) { numberError("Replicas", it, REPLICAS) }
        check("containerPort", containerPort) { numberError("Container port", it, PORTS) }
        check("serviceType", serviceType) { choiceError("Service type", it, SERVICE_TYPES) }
        if (hasService) {
            check("servicePort", servicePort) { numberError("Service port", it, PORTS) }
        }
    }

    override fun manifest(): String {
        val deployment = renderK8sManifest(
            mapOf(
                "apiVersion" to "apps/v1",
                "kind" to kind,
                "metadata" to metadata(),
                "spec" to mapOf(
                    "replicas" to number(replicas),
                    "selector" to mapOf("matchLabels" to mapOf("app" to name)),
                    "template" to mapOf(
                        "metadata" to mapOf("labels" to mapOf("app" to name)),
                        "spec" to podSpec(name, image, containerPort),
                    ),
                ),
            ),
        )
        if (!hasService) return deployment
        val service = ServiceDraft(
            name = name,
            namespace = namespace,
            selectorApp = name,
            port = servicePort,
            targetPort = containerPort,
            serviceType = serviceType,
        )
        return "$deployment---\n${service.manifest()}"
    }

    companion object {
        const val NO_SERVICE = "None"
        val SERVICE_TYPES = listOf(NO_SERVICE, ServiceDraft.CLUSTER_IP, ServiceDraft.NODE_PORT)
        val REPLICAS = 1..500
    }
}
