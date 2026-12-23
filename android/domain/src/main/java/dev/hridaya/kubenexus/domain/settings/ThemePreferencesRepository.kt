package dev.hridaya.kubenexus.domain.settings

import kotlinx.coroutines.flow.Flow

interface ThemePreferencesRepository {
    fun getThemeModeStream(): Flow<ThemeMode>
    fun getAmoledDarkStream(): Flow<Boolean>
    fun getDynamicColorStream(): Flow<Boolean>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setAmoledDark(enabled: Boolean)
    suspend fun setDynamicColor(enabled: Boolean)
}
