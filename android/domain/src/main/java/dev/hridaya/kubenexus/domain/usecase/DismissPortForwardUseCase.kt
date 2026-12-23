package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.domain.repository.PortForwardSessionRepository
import javax.inject.Inject

/** Removes a stopped port-forward from the list. */
class DismissPortForwardUseCase @Inject constructor(
    private val repository: PortForwardSessionRepository,
) {
    operator fun invoke(handleId: String) = repository.dismiss(handleId)
}
