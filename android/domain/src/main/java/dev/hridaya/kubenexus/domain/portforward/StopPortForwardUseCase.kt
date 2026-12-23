package dev.hridaya.kubenexus.domain.portforward

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class StopPortForwardUseCase @Inject constructor(
    private val repository: PortForwardSessionRepository,
) {
    suspend operator fun invoke(handleId: String): Result<Unit> = repository.stop(handleId)
}
