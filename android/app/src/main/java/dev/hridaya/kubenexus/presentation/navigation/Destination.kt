package dev.hridaya.kubenexus.presentation.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.ui.icons.AppIcons

enum class Destination(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int? = null,
) {
    Home(
        title = "Home",
        selectedIcon = AppIcons.Filled.Home,
        unselectedIcon = AppIcons.Outlined.Home,
    ),
    Resources(
        title = "Resources",
        selectedIcon = AppIcons.Filled.Category,
        unselectedIcon = AppIcons.Outlined.Category,
    ),
    Explore(
        title = "Explore",
        selectedIcon = AppIcons.Filled.Explore,
        unselectedIcon = AppIcons.Outlined.Explore,
    ),
    Settings(
        title = "Settings",
        selectedIcon = AppIcons.Filled.Settings,
        unselectedIcon = AppIcons.Outlined.Settings,
    ),
    ;

    companion object {
        val topLevelDestinations: List<Destination>
            get() = entries
    }
}
