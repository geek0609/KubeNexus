package dev.hridaya.kubenexus.presentation.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Scrim
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.domain.model.Cluster
import dev.hridaya.kubenexus.domain.model.ClusterConnectionStatus
import dev.hridaya.kubenexus.presentation.clusters.components.ClusterInfoSheet
import dev.hridaya.kubenexus.presentation.clusters.components.ClusterSelectorSection
import dev.hridaya.kubenexus.presentation.clusters.components.DeleteClusterDialog
import dev.hridaya.kubenexus.presentation.clusters.components.EditClusterDialog
import dev.hridaya.kubenexus.presentation.clusters.components.EmptyClustersView
import dev.hridaya.kubenexus.presentation.clusters.components.ErrorDialog
import dev.hridaya.kubenexus.presentation.common.OnTabReselect
import dev.hridaya.kubenexus.presentation.common.aboveSnackbar
import dev.hridaya.kubenexus.presentation.common.components.LoadingContent
import dev.hridaya.kubenexus.presentation.common.components.RefreshableBox
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.rememberFabVisible
import dev.hridaya.kubenexus.presentation.favourites.FavouritesSection
import dev.hridaya.kubenexus.presentation.favourites.FavouritesUiAction
import dev.hridaya.kubenexus.presentation.favourites.FavouritesViewModel
import dev.hridaya.kubenexus.presentation.home.components.CreateFabMenu
import dev.hridaya.kubenexus.presentation.home.components.HomeWorkloadsList
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.appBarColors

@Composable
fun HomeRoute(
    homeViewModel: HomeViewModel,
    favouritesViewModel: FavouritesViewModel,
    onAddCluster: () -> Unit,
    onNavigateToManageClusters: () -> Unit,
    onOpenResources: (ResourcePresentation<*>) -> Unit,
    onCreateResource: (ResourcePresentation<*>) -> Unit,
    modifier: Modifier = Modifier,
    activePortForwardCount: Int? = null,
    onOpenPortForwardSessions: () -> Unit = {},
) {
    val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val favourites by favouritesViewModel.favourites.collectAsStateWithLifecycle()
    val customResources by homeViewModel.customResources.collectAsStateWithLifecycle()

    HomeScreen(
        title = "Home",
        uiState = uiState,
        onAction = homeViewModel::onAction,
        onAddCluster = onAddCluster,
        creatableResources = favourites.orEmpty(),
        onCreateResource = onCreateResource,
        activePortForwardCount = activePortForwardCount,
        onOpenPortForwardSessions = onOpenPortForwardSessions,
        modifier = modifier,
    ) { listState ->
        HomeCategoriesList(
            uiState = uiState,
            onSelectCluster = { homeViewModel.onAction(HomeUiAction.SelectClusterClicked(it)) },
            onManageClusters = onNavigateToManageClusters,
            onRenameCluster = { homeViewModel.onAction(HomeUiAction.RequestEditCluster(it)) },
            onDeleteCluster = { homeViewModel.onAction(HomeUiAction.RequestDeleteCluster(it)) },
            onShowClusterInfo = { homeViewModel.onAction(HomeUiAction.ShowClusterInfo(it)) },
            listState = listState,
        ) {
            FavouritesSection(
                favourites = favourites,
                customResources = customResources,
                lastRefreshedAt = uiState.lastRefreshedAt,
                onOpenResources = onOpenResources,
                onAddFavourite = { favouritesViewModel.onAction(FavouritesUiAction.AddFavourite(it)) },
                onRemoveFavourite = {
                    favouritesViewModel.onAction(
                        FavouritesUiAction.RemoveFavourite(
                            it
                        )
                    )
                },
                onMoveFavourite = { presentation, toIndex ->
                    favouritesViewModel.onAction(
                        FavouritesUiAction.MoveFavourite(presentation, toIndex)
                    )
                },
            )
        }
    }

    uiState.editingCluster?.let { cluster ->
        EditClusterDialog(
            cluster = cluster,
            onDismiss = { homeViewModel.onAction(HomeUiAction.DismissEditCluster) },
            onSaveName = { id, newName ->
                homeViewModel.onAction(HomeUiAction.SaveClusterName(id, newName))
            },
        )
    }

    uiState.clusterInfo?.let { info ->
        ClusterInfoSheet(
            state = info,
            onDismiss = { homeViewModel.onAction(HomeUiAction.DismissClusterInfo) },
        )
    }

    uiState.clusterToDelete?.let { cluster ->
        DeleteClusterDialog(
            cluster = cluster,
            onDismiss = { homeViewModel.onAction(HomeUiAction.DismissDeleteCluster) },
            onConfirmDelete = { id -> homeViewModel.onAction(HomeUiAction.ConfirmDeleteCluster(id)) },
        )
    }
}

/** Home tab categories: the cluster picker, then [favourites]. */
@Composable
private fun HomeCategoriesList(
    uiState: HomeUiState,
    onSelectCluster: (String) -> Unit,
    onManageClusters: () -> Unit,
    onRenameCluster: (Cluster) -> Unit,
    onDeleteCluster: (Cluster) -> Unit,
    onShowClusterInfo: (Cluster) -> Unit,
    listState: LazyListState,
    favourites: @Composable () -> Unit,
) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "category/Cluster") {
            ClusterSelectorSection(
                clusters = uiState.clusters,
                activeClusterId = uiState.activeCluster?.id,
                connectionStatus = uiState.clusterConnectionStatus,
                usage = uiState.usage,
                onSelectCluster = onSelectCluster,
                onManageClustersClick = onManageClusters,
                onRenameCluster = onRenameCluster,
                onDeleteCluster = onDeleteCluster,
                onShowClusterInfo = onShowClusterInfo,
            )
        }

        item(key = "category/Favourite") {
            favourites()
        }
    }
}

@Composable
fun ResourcesRoute(
    viewModel: HomeViewModel,
    onAddCluster: () -> Unit,
    onOpenResources: (ResourcePresentation<*>) -> Unit,
    onCreateResource: (ResourcePresentation<*>) -> Unit,
    modifier: Modifier = Modifier,
    activePortForwardCount: Int? = null,
    onOpenPortForwardSessions: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val customResources by viewModel.customResources.collectAsStateWithLifecycle()

    // Toasts are shown by MainScreen, the single collector of viewModel.effects.

    HomeScreen(
        title = "Resources",
        subtitle = uiState.activeCluster?.name,
        uiState = uiState,
        onAction = viewModel::onAction,
        onAddCluster = onAddCluster,
        creatableResources = ResourceCatalog.all,
        onCreateResource = onCreateResource,
        activePortForwardCount = activePortForwardCount,
        onOpenPortForwardSessions = onOpenPortForwardSessions,
        modifier = modifier,
    ) { listState ->
        HomeWorkloadsList(
            lastRefreshedAt = uiState.lastRefreshedAt,
            onOpenResources = onOpenResources,
            customResources = customResources,
            listState = listState,
        )
    }
}

/** The frame shared by the Home and Resources tabs. [content] is shown once a cluster exists. */
@Composable
fun HomeScreen(
    title: String,
    uiState: HomeUiState,
    onAction: (HomeUiAction) -> Unit,
    onAddCluster: () -> Unit,
    creatableResources: List<ResourcePresentation<*>>,
    onCreateResource: (ResourcePresentation<*>) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    activePortForwardCount: Int? = null,
    onOpenPortForwardSessions: () -> Unit = {},
    content: @Composable (LazyListState) -> Unit,
) {
    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.LargeFlexibleAppBarWithSubtitleExpandedHeight,
    )
    val listState = rememberLazyListState()
    val fabVisible = listState.rememberFabVisible()
    OnTabReselect {
        listState.animateScrollToItem(0)
    }
    // The menu is outside the Scaffold, which would draw the app bar over its scrim.
    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                LargeFlexibleTopAppBar(
                    title = { Text(text = title) },
                    subtitle = subtitle?.let { { Text(text = it) } },
                    actions = {
                        if (activePortForwardCount != null) {
                            IconButton(
                                onClick = onOpenPortForwardSessions,
                                shapes = IconButtonDefaults.shapes()
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (activePortForwardCount > 0) {
                                            Badge {
                                                Text(text = "$activePortForwardCount")
                                            }
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Outlined.SettingsEthernet,
                                        contentDescription = "Active port forward sessions ($activePortForwardCount)",
                                    )
                                }
                            }
                        }
                    },
                    colors = appBarColors(),
                    scrollBehavior = scrollBehavior,
                )
            },

            ) { innerPadding ->
            RefreshableBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = { onAction(HomeUiAction.RefreshWorkloads) },
                appBarScrollConnection = scrollBehavior.nestedScrollConnection,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                when {
                    uiState.isLoading -> {
                        LoadingContent(message = "Connecting to cluster")
                    }

                    uiState.clusters.isEmpty() -> {
                        EmptyClustersView(
                            onAddClusterClick = onAddCluster,
                        )
                    }

                    else -> content(listState)
                }
            }
        }

        AnimatedVisibility(
            visible = uiState.showFabMenu,
            enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
        ) {
            Scrim(
                contentDescription = "Close menu",
                onClick = { onAction(HomeUiAction.DismissFabMenu) },
            )
        }

        if (uiState.clusters.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Bottom),
                    ),
                contentAlignment = Alignment.BottomEnd,
            ) {
                CreateFabMenu(
                    expanded = uiState.showFabMenu,
                    visible = fabVisible,
                    onExpandedChange = { expanded ->
                        onAction(if (expanded) HomeUiAction.OpenFabMenu else HomeUiAction.DismissFabMenu)
                    },
                    creatableResources = creatableResources,
                    onAddResourceClick = onCreateResource,
                    onAddClusterClick = {
                        onAction(HomeUiAction.DismissFabMenu)
                        onAddCluster()
                    },
                    modifier = Modifier.aboveSnackbar(),
                )
            }
        }

        uiState.errorDialogData?.let { errorData ->
            ErrorDialog(
                data = errorData,
                onDismiss = { onAction(HomeUiAction.DismissErrorDialog) },
            )
        }
    }
}

@PreviewScreenSizes
@Composable
private fun HomeScreenPreview() {
    KubeNexusTheme {
        HomeScreen(
            title = "Resources",
            uiState = HomeUiState(
                clusters = listOf(
                    Cluster(
                        id = "1",
                        name = "production-cluster",
                        serverUrl = "https://10.0.0.1:6443",
                        contextName = "prod",
                        userName = "admin",
                        namespace = "default",
                        isActive = true,
                    )
                ),
                activeCluster = Cluster(
                    id = "1",
                    name = "production-cluster",
                    serverUrl = "https://10.0.0.1:6443",
                    contextName = "prod",
                    userName = "admin",
                    namespace = "default",
                    isActive = true,
                ),
                clusterConnectionStatus = ClusterConnectionStatus.CONNECTED,
            ),
            onAction = {},
            onAddCluster = {},
            creatableResources = ResourceCatalog.all,
            onCreateResource = {},
        ) { listState ->
            HomeWorkloadsList(
                lastRefreshedAt = null,
                onOpenResources = {},
                listState = listState,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenEmptyPreview() {
    KubeNexusTheme {
        HomeScreen(
            title = "Home",
            uiState = HomeUiState(
                clusters = emptyList(),
                activeCluster = null,
            ),
            onAction = {},
            onAddCluster = {},
            creatableResources = ResourceCatalog.all,
            onCreateResource = {},
        ) { listState ->
            HomeWorkloadsList(
                lastRefreshedAt = null,
                onOpenResources = {},
                listState = listState,
            )
        }
    }
}
