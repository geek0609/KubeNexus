package dev.hridaya.kubenexus.domain.settings

import javax.inject.Inject

class SetThemeModeUseCase @Inject constructor(
    private val repository: ThemePreferencesRepository,
) {
    suspend operator fun invoke(mode: ThemeMode) = repository.setThemeMode(mode)
}
