package dev.hridaya.kubenexus.domain.logs

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Asks the server at a host which paste protocol it speaks. Nothing but the request is sent. */
class DetectLogPasteServerUseCase @Inject constructor(private val repository: LogPasteRepository) {
    suspend operator fun invoke(host: String): Result<LogPasteProvider> = repository.detect(host)
}
