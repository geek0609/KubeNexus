package dev.hridaya.kubenexus.domain.logcat

import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetLogcatStreamUseCase @Inject constructor(private val repository: LogcatRepository) {
    operator fun invoke(maxBufferSize: Int): Flow<List<LogcatEntry>> =
        repository.streamLogs(maxBufferSize)
}
