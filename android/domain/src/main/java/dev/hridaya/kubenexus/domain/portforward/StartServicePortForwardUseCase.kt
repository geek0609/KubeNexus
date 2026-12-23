package dev.hridaya.kubenexus.domain.portforward

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Opens 127.0.0.1:localPort to a service port through the pod resolved for it. */
class StartServicePortForwardUseCase @Inject constructor(
    private val repository: PortForwardSessionRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        namespace: String,
        serviceName: String,
        localPort: Int,
        servicePort: Int,
        target: ServiceForwardTarget,
    ): Result<String> =
        repository.start(clusterId, namespace, serviceName, localPort, servicePort, target)
}
