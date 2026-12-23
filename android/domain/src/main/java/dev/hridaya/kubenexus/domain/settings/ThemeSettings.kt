package dev.hridaya.kubenexus.domain.settings

data class ThemeSettings(
    val mode: ThemeMode,
    /** Pure black backgrounds in dark mode. */
    val amoledDark: Boolean,
    /** Colours taken from the wallpaper instead of the app's own. */
    val dynamicColor: Boolean,
)
