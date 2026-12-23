package dev.hridaya.kubenexus.presentation.testing

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionRepository
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionStatus
import dev.hridaya.kubenexus.domain.portforward.ServiceForwardTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Opens every forward under a fresh "pf-N" handle; a stopped one stays until dismissed. When set,
 * [startError] fails each start instead.
 */
class FakePortForwardSessionRepository : PortForwardSessionRepository {

    override val sessions = MutableStateFlow<List<ActivePortForwardSession>>(emptyList())
    override val isForwarding = MutableStateFlow(false)
    var startError: AppError? = null

    override suspend fun start(
        clusterId: String?,
        namespace: String,
        serviceName: String,
        localPort: Int,
        servicePort: Int,
        target: ServiceForwardTarget,
    ): Result<String> {
        startError?.let { return Result.Error(it) }
        val handleId = "pf-${sessions.value.size + 1}"
        sessions.update {
            it + ActivePortForwardSession(
                handleId = handleId,
                clusterId = clusterId,
                namespace = namespace,
                serviceName = serviceName,
                podName = target.podName,
                localPort = localPort,
                remotePort = servicePort,
                podPort = target.podPort,
                status = PortForwardSessionStatus.READY,
            )
        }
        return Result.Success(handleId)
    }

    override suspend fun stop(handleId: String): Result<Unit> {
        setStatus(handleId, PortForwardSessionStatus.STOPPED)
        return Result.Success(Unit)
    }

    override fun stopAll(message: String?) = sessions.update { list ->
        list.map { it.copy(status = PortForwardSessionStatus.STOPPED, message = message) }
    }

    override suspend fun restart(handleId: String) =
        setStatus(handleId, PortForwardSessionStatus.READY)

    override fun dismiss(handleId: String) =
        sessions.update { list -> list.filterNot { it.handleId == handleId } }

    private fun setStatus(handleId: String, status: PortForwardSessionStatus) =
        sessions.update { list ->
            list.map { if (it.handleId == handleId) it.copy(status = status) else it }
        }
}
