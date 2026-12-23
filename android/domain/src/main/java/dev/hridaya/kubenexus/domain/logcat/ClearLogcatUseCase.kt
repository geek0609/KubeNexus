package dev.hridaya.kubenexus.domain.logcat

import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

class ClearLogcatUseCase @Inject constructor(private val repository: LogcatRepository) {
    suspend operator fun invoke(): Result<Unit> = repository.clearLogs()
}
