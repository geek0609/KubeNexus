package dev.hridaya.kubenexus.domain.logs

import javax.inject.Inject

class SaveLogPasteSettingsUseCase @Inject constructor(private val repository: LogPasteRepository) {
    suspend operator fun invoke(settings: LogPasteSettings) = repository.save(settings)
}
