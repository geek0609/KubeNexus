package dev.hridaya.kubenexus.domain.portforward

import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Every port-forward the app has open or has recently closed, on any cluster. */
class ObservePortForwardSessionsUseCase @Inject constructor(
    private val repository: PortForwardSessionRepository,
) {
    operator fun invoke(): StateFlow<List<ActivePortForwardSession>> = repository.sessions
}
