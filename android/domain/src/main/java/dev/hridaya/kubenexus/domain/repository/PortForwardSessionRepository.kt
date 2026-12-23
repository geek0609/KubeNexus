package dev.hridaya.kubenexus.domain.repository

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.model.ServiceForwardTarget
import kotlinx.coroutines.flow.StateFlow

/** The app's port-forwards, opened by cluster id so credentials stay in the data layer. */
interface PortForwardSessionRepository {

    val sessions: StateFlow<List<ActivePortForwardSession>>

    /** True while any forward is open or being opened, which is as long as the app must stay alive. */
    val isForwarding: StateFlow<Boolean>

    /** Opens 127.0.0.1:[localPort] to [servicePort] through the pod [target] resolved for it. */
    suspend fun start(
        clusterId: String?,
        namespace: String,
        serviceName: String,
        localPort: Int,
        servicePort: Int,
        target: ServiceForwardTarget,
    ): Result<String>

    suspend fun stop(handleId: String): Result<Unit>

    /** Closes every forward. Give a [message] when it was not the user's doing. */
    fun stopAll(message: String? = null)

    /** Reopens a stopped forward on the same port and target; a failure shows on its session. */
    suspend fun restart(handleId: String)

    /** Forgets a stopped forward. */
    fun dismiss(handleId: String)
}
