package dev.hridaya.kubenexus.presentation.testing

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.data.portforward.PortForwardKeepAlive
import dev.hridaya.kubenexus.data.portforward.PortForwardListener
import dev.hridaya.kubenexus.data.portforward.PortForwardRepository

/** Opens every forward under a fresh "pf-N" handle, recording the kubeconfigs and stops. */
class FakePortForwardRepository : PortForwardRepository {
    val startedWith = mutableListOf<String>()
    val stopped = mutableListOf<String>()

    override fun start(
        rawKubeconfig: String,
        namespace: String,
        podName: String,
        localPort: Int,
        remotePort: Int,
        listener: PortForwardListener,
    ): Result<String> {
        startedWith += rawKubeconfig
        return Result.Success("pf-${startedWith.size}")
    }

    override fun stop(handleId: String): Result<Unit> {
        stopped += handleId
        return Result.Success(Unit)
    }
}

/** For tests that have no foreground service to keep alive. */
object NoOpPortForwardKeepAlive : PortForwardKeepAlive {
    override fun start() = Unit

    override fun dismiss() = Unit
}
