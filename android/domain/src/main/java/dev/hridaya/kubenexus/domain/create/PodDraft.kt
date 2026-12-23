package dev.hridaya.kubenexus.domain.create

import dev.hridaya.kubenexus.core.common.util.K8sNames
import dev.hridaya.kubenexus.core.common.util.renderK8sManifest
import dev.hridaya.kubenexus.domain.common.PORTS
import dev.hridaya.kubenexus.domain.common.fieldErrors
import dev.hridaya.kubenexus.domain.common.imageError
import dev.hridaya.kubenexus.domain.common.nameError
import dev.hridaya.kubenexus.domain.common.namespaceError
import dev.hridaya.kubenexus.domain.common.numberError

data class PodDraft(
    override val name: String = "",
    override val namespace: String = K8sNames.DEFAULT_NAMESPACE,
    val image: String = "",
    /** Blank means no port. */
    val containerPort: String = "",
) : CreateDraft {

    override val kind get() = "Pod"

    override fun inNamespace(namespace: String) = copy(namespace = namespace)

    override fun validate(requireAll: Boolean) = fieldErrors(requireAll) {
        check("name", name, ::nameError)
        check("namespace", namespace, ::namespaceError)
        check("image", image, ::imageError)
        if (containerPort.isNotBlank()) {
            check("containerPort", containerPort) { numberError("Container port", it, PORTS) }
        }
    }

    override fun manifest() = renderK8sManifest(
        mapOf(
            "apiVersion" to "v1",
            "kind" to kind,
            "metadata" to metadata(),
            "spec" to podSpec(name, image, containerPort),
        ),
    )
}
