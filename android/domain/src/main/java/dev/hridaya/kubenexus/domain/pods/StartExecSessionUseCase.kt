package dev.hridaya.kubenexus.domain.pods

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Runs a command, usually a shell, in a container with a terminal attached. */
class StartExecSessionUseCase @Inject constructor(private val podRepository: PodRepository) {
    suspend operator fun invoke(
        clusterId: String?,
        container: ContainerRef,
        command: String,
        listener: TerminalListener,
    ): Result<TerminalSession> =
        podRepository.startExecSession(clusterId, container, command, listener)
}
