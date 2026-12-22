package dev.hridaya.kubenexus.presentation.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.ui.icons.AppIcons

enum class Destination(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int? = null,
) {
    Home(
        route = "home",
        title = "Home",
        selectedIcon = AppIcons.Filled.Home,
        unselectedIcon = AppIcons.Outlined.Home,
    ),
    Resources(
        route = "resources",
        title = "Resources",
        selectedIcon = AppIcons.Filled.Category,
        unselectedIcon = AppIcons.Outlined.Category,
    ),
    Explore(
        route = "explore",
        title = "Explore",
        selectedIcon = AppIcons.Filled.Explore,
        unselectedIcon = AppIcons.Outlined.Explore,
    ),
    Settings(
        route = "settings",
        title = "Settings",
        selectedIcon = AppIcons.Filled.Settings,
        unselectedIcon = AppIcons.Outlined.Settings,
    ),
    ;

    companion object {
        val Favourites: Destination get() = Home

        val topLevelDestinations: List<Destination>
            get() = entries

        fun fromRoute(route: String?): Destination {
            return when (route?.substringBefore("/")) {
                Home.route, "favourites" -> Home
                Resources.route -> Resources
                Explore.route -> Explore
                Settings.route -> Settings
                else -> Home
            }
        }
    }
}
