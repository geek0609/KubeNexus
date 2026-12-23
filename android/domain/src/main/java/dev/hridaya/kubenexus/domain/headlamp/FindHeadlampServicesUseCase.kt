package dev.hridaya.kubenexus.domain.headlamp

import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceRepository
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import javax.inject.Inject

/**
 * Finds the Services of a cluster's Headlamp installs. Empty when there are none or the cluster
 * does not let them be read.
 *
 * The Helm chart labels its Service. The plain manifest does not, so that one is looked up by the
 * fixed name and namespace it installs to.
 */
class FindHeadlampServicesUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(clusterId: String): List<HeadlampService> {
        val fromChart = resourceRepository.list(
            clusterId = clusterId,
            kind = ResourceKinds.Services,
            scope = NamespaceScope.All,
            matchLabels = mapOf("app.kubernetes.io/name" to "headlamp"),
        ).getOrNull().orEmpty().mapNotNull {
            headlampService(clusterId, it.namespace, it.name, it.ports)
        }
        val fromManifest = resourceRepository.describe(
            clusterId = clusterId,
            kind = ResourceKinds.Services,
            namespace = "kube-system",
            name = "headlamp",
        ).getOrNull()?.takeIf { it.selector["k8s-app"] == "headlamp" }?.let {
            headlampService(clusterId, it.namespace, it.name, it.ports)
        }
        return (fromChart + listOfNotNull(fromManifest)).distinct()
    }

    /** The chart names the web port "http" and can add others; the manifest has one unnamed port. */
    private fun headlampService(
        clusterId: String,
        namespace: String,
        name: String,
        ports: List<ServicePortDetail>,
    ): HeadlampService? = (ports.find { it.name == "http" } ?: ports.firstOrNull())
        ?.let { HeadlampService(clusterId, namespace, name, it.port) }
}
