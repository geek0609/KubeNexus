package dev.hridaya.kubenexus.presentation.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Badge
import androidx.compose.material3.FadeThroughNavigationTransitions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.explore.ExploreRoute
import dev.hridaya.kubenexus.presentation.explore.ExploreViewModel
import dev.hridaya.kubenexus.presentation.favourites.FavouritesViewModel
import dev.hridaya.kubenexus.presentation.home.HomeRoute
import dev.hridaya.kubenexus.presentation.home.HomeUiAction
import dev.hridaya.kubenexus.presentation.home.HomeViewModel
import dev.hridaya.kubenexus.presentation.home.ResourcesRoute
import dev.hridaya.kubenexus.presentation.navigation.Destination
import dev.hridaya.kubenexus.presentation.navigation.Screen
import dev.hridaya.kubenexus.presentation.settings.SettingsScreen
import dev.hridaya.kubenexus.presentation.settings.SettingsViewModel

@Composable
internal fun MainTopLevelScaffold(
    homeViewModel: HomeViewModel,
    onAddCluster: () -> Unit,
    currentDestination: Destination,
    onSelectDestination: (Destination) -> Unit,
    onOpen: (Screen) -> Unit,
    activeForwardCount: Int,
    onOpenPortForwardSessions: () -> Unit,
    tabStateHolder: SaveableStateHolder,
    modifier: Modifier = Modifier,
) {
    val favouritesViewModel: FavouritesViewModel = hiltViewModel()

    NavigationSuiteScaffold(
        navigationItems = {
            Destination.topLevelDestinations.forEach { destination ->
                val selected = currentDestination == destination
                NavigationSuiteItem(
                    selected = selected,
                    onClick = {
                        homeViewModel.onAction(HomeUiAction.DismissFabMenu)
                        onSelectDestination(destination)
                    },
                    icon = {
                        Icon(
                            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = null,
                        )
                    },
                    label = { Text(text = destination.title) },
                    badge = destination.badgeCount?.let { count -> { Badge { Text(text = "$count") } } },
                )
            }
        },
        modifier = modifier.fillMaxSize(),
    ) {
        AnimatedContent(
            targetState = currentDestination,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { FadeThroughNavigationTransitions.transform() },
            label = "destination",
        ) { destination ->
            tabStateHolder.SaveableStateProvider(destination.name) {
                when (destination) {
                    Destination.Home -> {
                        HomeRoute(
                            homeViewModel = homeViewModel,
                            favouritesViewModel = favouritesViewModel,
                            onAddCluster = onAddCluster,
                            onNavigateToManageClusters = { onOpen(Screen.ManageClusters) },
                            onOpenResources = { onOpen(Screen.ResourceList(it.key)) },
                            onCreateResource = { onOpen(Screen.CreateResource(it.key)) },
                            activePortForwardCount = activeForwardCount,
                            onOpenPortForwardSessions = onOpenPortForwardSessions,
                        )
                    }

                    Destination.Resources -> {
                        ResourcesRoute(
                            viewModel = homeViewModel,
                            onAddCluster = onAddCluster,
                            onOpenResources = { onOpen(Screen.ResourceList(it.key)) },
                            onCreateResource = { onOpen(Screen.CreateResource(it.key)) },
                            activePortForwardCount = activeForwardCount,
                            onOpenPortForwardSessions = onOpenPortForwardSessions,
                        )
                    }

                    Destination.Explore -> {
                        val exploreViewModel: ExploreViewModel = hiltViewModel()
                        ExploreRoute(
                            viewModel = exploreViewModel,
                        )
                    }

                    Destination.Settings -> {
                        val settingsViewModel: SettingsViewModel = hiltViewModel()
                        val logPasteSettings by settingsViewModel.logPasteSettings.collectAsStateWithLifecycle()
                        SettingsScreen(
                            logPasteSettings = logPasteSettings,
                            onLogPasteSettingsChange = settingsViewModel::saveLogPasteSettings,
                            onDetectLogPasteServer = settingsViewModel::detectLogPasteServer,
                            onNavigateToLogcat = { onOpen(Screen.Logcat) },
                            onNavigateToOpenSourceLicenses = { onOpen(Screen.OpenSourceLicenses) },
                            onClearCachedData = { homeViewModel.onAction(HomeUiAction.ClearCachedData) },
                        )
                    }
                }
            }
        }
    }
}
