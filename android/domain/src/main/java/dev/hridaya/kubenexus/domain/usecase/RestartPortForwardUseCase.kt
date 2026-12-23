package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.domain.repository.PortForwardSessionRepository
import javax.inject.Inject

/** Reopens a stopped port-forward on the same local port and target. */
class RestartPortForwardUseCase @Inject constructor(
    private val repository: PortForwardSessionRepository,
) {
    suspend operator fun invoke(handleId: String) = repository.restart(handleId)
}
