package dev.hridaya.kubenexus.domain.settings

import javax.inject.Inject

class SetDynamicColorUseCase @Inject constructor(
    private val repository: ThemePreferencesRepository,
) {
    suspend operator fun invoke(enabled: Boolean) = repository.setDynamicColor(enabled)
}
