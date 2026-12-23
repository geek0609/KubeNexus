package dev.hridaya.kubenexus.presentation.resources.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.MediumFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.aboveSnackbar
import dev.hridaya.kubenexus.presentation.common.components.NamespaceChipRow
import dev.hridaya.kubenexus.presentation.common.components.NamespaceFilterButton
import dev.hridaya.kubenexus.presentation.common.components.NamespaceFilterSheet
import dev.hridaya.kubenexus.presentation.common.components.RefreshableBox
import dev.hridaya.kubenexus.presentation.common.components.SearchField
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.components.excludingBottom
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.presentation.common.rememberFabVisible
import dev.hridaya.kubenexus.presentation.common.share.ClipboardHelper
import dev.hridaya.kubenexus.presentation.deployments.detail.components.DeleteDeploymentDialog
import dev.hridaya.kubenexus.presentation.pods.detail.components.DeletePodConfirmDialog
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.RowDetail
import dev.hridaya.kubenexus.presentation.resources.kinds.ServicesPresentation
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceCard
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListEmpty
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListLoading
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListNoMatch
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListSyncError
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListSyncIssue
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.appBarColors

@Composable
fun ResourceListRoute(
    presentation: ResourcePresentation<*>,
    viewModel: ResourceListViewModel,
    onNavigateBack: () -> Unit,
    onOpenResource: (ResourceRow) -> Unit,
    modifier: Modifier = Modifier,
    onCreateResource: (() -> Unit)? = null,
    onOpenLogs: (ResourceRow) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalAppMessenger.current
    LaunchedEffect(uiState.message) {
        uiState.message?.let {
            messenger.show(it)
            viewModel.onAction(ResourceListUiAction.MessageShown)
        }
    }
    // Runs each time the list is shown, including on the way back from a detail
    // or create screen, so it reflects what was just changed there.
    ResourceListScreen(
        presentation = presentation,
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        onOpenResource = onOpenResource,
        onCreateResource = onCreateResource,
        onOpenLogs = onOpenLogs,
        modifier = modifier,
    )
}

/** The searchable, namespace-filtered list of one resource kind. */
@Composable
fun ResourceListScreen(
    presentation: ResourcePresentation<*>,
    uiState: ResourceListUiState,
    onAction: (ResourceListUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenResource: (ResourceRow) -> Unit,
    modifier: Modifier = Modifier,
    onCreateResource: (() -> Unit)? = null,
    onOpenLogs: (ResourceRow) -> Unit = {},
) {
    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val visibleRows = remember(uiState.rows, searchQuery) {
        uiState.rows.filter { it.matches(searchQuery) }
    }

    var deleting by remember { mutableStateOf<ResourceRow?>(null) }
    val isPod = presentation.kind == ResourceKinds.Pods
    val isDeployment = presentation.kind == ResourceKinds.Deployments
    deleting?.let { row ->
        val confirm = {
            onAction(ResourceListUiAction.Delete(row.namespace, row.name))
            deleting = null
        }
        // Only the kinds whose own screens can delete, with the same question.
        if (isPod) {
            DeletePodConfirmDialog(
                podName = row.name,
                namespace = row.namespace,
                isDeletingPod = false,
                onConfirm = confirm,
                onDismiss = { deleting = null },
            )
        } else {
            DeleteDeploymentDialog(
                deploymentName = row.name,
                namespace = row.namespace,
                onConfirm = confirm,
                onDismiss = { deleting = null },
            )
        }
    }

    var showNamespaceSheet by rememberSaveable { mutableStateOf(false) }
    if (showNamespaceSheet) {
        NamespaceFilterSheet(
            namespaces = uiState.namespaces,
            selected = uiState.selectedNamespaces,
            pinned = uiState.pinnedNamespaces,
            showSystem = uiState.showSystemNamespaces,
            offline = uiState.isOffline,
            onTogglePinned = { onAction(ResourceListUiAction.TogglePinned(it)) },
            onShowSystemChange = { onAction(ResourceListUiAction.SetShowSystemNamespaces(it)) },
            onApply = { onAction(ResourceListUiAction.SetNamespaces(it)) },
            onDismiss = { showNamespaceSheet = false },
        )
    }

    val namespaced = presentation.namespaced
    val subtitle = buildString {
        if (uiState.isOffline) append("Offline \u00b7 ")
        append("${visibleRows.size} ${presentation.title.lowercase()}")
    }

    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.MediumFlexibleAppBarWithSubtitleExpandedHeight,
    )
    val listState = rememberLazyListState()
    val fabVisible = listState.rememberFabVisible()
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(text = presentation.title) },
                subtitle = {
                    Text(
                        text = subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = AppIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                colors = appBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            if (onCreateResource != null) {
                MediumFloatingActionButton(
                    onClick = onCreateResource,
                    modifier = Modifier
                        .aboveSnackbar()
                        .animateFloatingActionButton(
                            visible = fabVisible,
                            alignment = Alignment.BottomEnd,
                        ),
                ) {
                    Icon(
                        imageVector = AppIcons.Filled.Add,
                        contentDescription = "Add ${presentation.singularTitle}",
                        modifier = Modifier.size(FloatingActionButtonDefaults.MediumIconSize),
                    )
                }
            }
        },
    ) { innerPadding ->
        RefreshableBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { onAction(ResourceListUiAction.Refresh) },
            appBarScrollConnection = scrollBehavior.nestedScrollConnection,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.excludingBottom()),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    SearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = presentation.searchHint,
                        modifier = Modifier.weight(1f),
                    )
                    if (namespaced) {
                        NamespaceFilterButton(
                            selected = uiState.selectedNamespaces,
                            onOpenPicker = { showNamespaceSheet = true },
                        )
                    }
                }

                // Above the list and not inside it, so the chips stay put while the content below changes.
                if (namespaced) {
                    NamespaceChipRow(
                        selected = uiState.selectedNamespaces,
                        pinned = uiState.pinnedNamespaces,
                        onToggleNamespace = { onAction(ResourceListUiAction.ToggleNamespace(it)) },
                        onClearSelection = { onAction(ResourceListUiAction.SetNamespaces(emptySet())) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                when {
                    uiState.isLoading -> ResourceListLoading()

                    uiState.showsSyncError -> ResourceListSyncError(
                        title = presentation.title,
                        onRetry = { onAction(ResourceListUiAction.Refresh) },
                    )

                    uiState.rows.isEmpty() -> ResourceListEmpty(
                        title = presentation.title,
                        icon = presentation.icon,
                        selectedNamespaces = uiState.selectedNamespaces,
                        onShowAllNamespaces = { onAction(ResourceListUiAction.SetNamespaces(emptySet())) },
                    )

                    visibleRows.isEmpty() -> ResourceListNoMatch(
                        title = presentation.title,
                        onClearSearch = { searchQuery = "" },
                        onSearchAllNamespaces = uiState.selectedNamespaces.takeIf { it.isNotEmpty() }
                            ?.let {
                                { onAction(ResourceListUiAction.SetNamespaces(emptySet())) }
                            },
                    )

                    else -> LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 96.dp + innerPadding.calculateBottomPadding(),
                        ),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        uiState.banner?.let { issue ->
                            item(key = "sync-issue", contentType = "issue") {
                                Box(Modifier.itemMotion()) {
                                    ResourceListSyncIssue(
                                        message = issue,
                                        onRetry = { onAction(ResourceListUiAction.Refresh) },
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }
                            }
                        }
                        itemsIndexed(
                            visibleRows,
                            key = { _, row -> row.id },
                            contentType = { _, _ -> "resource" },
                        ) { index, row ->
                            Box(Modifier.itemMotion()) {
                                var menuOpen by remember { mutableStateOf(false) }
                                ResourceCard(
                                    row = row,
                                    showNamespace = uiState.showsNamespaces,
                                    onClick = { onOpenResource(row) },
                                    onLongClick = { menuOpen = true },
                                    shape = segmentedShape(index, visibleRows.size),
                                )
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Copy name") },
                                        onClick = {
                                            menuOpen = false
                                            ClipboardHelper.copy(
                                                context,
                                                "Name",
                                                row.name,
                                                sensitive = false
                                            )
                                        },
                                    )
                                    if (isPod || isDeployment) {
                                        DropdownMenuItem(
                                            text = { Text("Logs") },
                                            onClick = {
                                                menuOpen = false
                                                onOpenLogs(row)
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    "Delete",
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                menuOpen = false
                                                deleting = row
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@PreviewScreenSizes
@Composable
private fun ResourceListScreenPreview() {
    KubeNexusTheme {
        ResourceListScreen(
            presentation = ServicesPresentation,
            uiState = ResourceListUiState(
                isLoaded = true,
                rows = listOf(
                    ResourceRow(
                        id = "default_web",
                        name = "web-frontend",
                        namespace = "default",
                        badge = "ClusterIP",
                        details = listOf(
                            RowDetail(
                                "10.96.0.42",
                                label = "IP:",
                                monospace = true
                            )
                        ),
                        createdAtMillis = System.currentTimeMillis(),
                    ),
                ),
            ),
            onAction = {},
            onNavigateBack = {},
            onOpenResource = {},
            onCreateResource = {},
        )
    }
}
