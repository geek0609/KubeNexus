package dev.hridaya.kubenexus.presentation.services.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.domain.model.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.model.K8sEventSummary
import dev.hridaya.kubenexus.domain.model.Pod
import dev.hridaya.kubenexus.domain.model.ServiceDetails
import dev.hridaya.kubenexus.domain.model.ServicePortDetail
import dev.hridaya.kubenexus.presentation.common.aboveSnackbar
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.EventsAccordion
import dev.hridaya.kubenexus.presentation.common.components.MetadataEntriesCard
import dev.hridaya.kubenexus.presentation.common.components.ObjectMetadataCard
import dev.hridaya.kubenexus.presentation.common.components.PodsAccordion
import dev.hridaya.kubenexus.presentation.common.components.RefreshableBox
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.components.excludingBottom
import dev.hridaya.kubenexus.presentation.common.rememberNotificationPermissionRequest
import dev.hridaya.kubenexus.presentation.portforward.ForwardedPortsSection
import dev.hridaya.kubenexus.presentation.portforward.PortForwardUiState
import dev.hridaya.kubenexus.presentation.portforward.sessions.PortForwardSessionsUiAction
import dev.hridaya.kubenexus.presentation.portforward.sessions.PortForwardSessionsViewModel
import dev.hridaya.kubenexus.presentation.services.detail.components.ServiceExternalIpsCard
import dev.hridaya.kubenexus.presentation.services.detail.components.ServiceOverviewCard
import dev.hridaya.kubenexus.presentation.services.detail.components.ServicePortForwardDialog
import dev.hridaya.kubenexus.presentation.services.detail.components.ServicePortsCard
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.appBarColors

@Composable
fun ServiceDetailRoute(
    viewModel: ServiceDetailViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPod: (Pod) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val servicePortForwardViewModel: ServicePortForwardViewModel = hiltViewModel(
        key = "port_forward_service_${uiState.namespace}_${uiState.serviceName}",
        creationCallback = { factory: ServicePortForwardViewModel.Factory ->
            factory.create(
                serviceName = uiState.serviceName,
                namespace = uiState.namespace,
            )
        },
    )
    val portForwardUiState by servicePortForwardViewModel.uiState.collectAsStateWithLifecycle()
    val portForwardSessionsViewModel: PortForwardSessionsViewModel = hiltViewModel()
    val requestNotificationPermission = rememberNotificationPermissionRequest()

    ServiceDetailScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        portForwardUiState = portForwardUiState,
        onPortForwardStart = { localPort, servicePort ->
            uiState.service?.let { service ->
                requestNotificationPermission()
                servicePortForwardViewModel.start(service, localPort, servicePort)
            }
        },
        onPortForwardAction = portForwardSessionsViewModel::onAction,
        onPortForwardDismissError = servicePortForwardViewModel::dismissError,
        onOpenPod = onOpenPod,
        modifier = modifier,
    )
}

@Composable
fun ServiceDetailScreen(
    uiState: ServiceDetailUiState,
    onAction: (ServiceDetailUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    portForwardUiState: PortForwardUiState = PortForwardUiState(),
    onPortForwardStart: (localPort: Int, servicePort: Int) -> Unit = { _, _ -> },
    onPortForwardAction: (PortForwardSessionsUiAction) -> Unit = {},
    onPortForwardDismissError: () -> Unit = {},
    onOpenPod: (Pod) -> Unit = {},
) {
    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.MediumFlexibleAppBarWithSubtitleExpandedHeight,
    )
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            MediumFlexibleTopAppBar(
                title = {
                    Text(
                        text = uiState.serviceName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                subtitle = { Text(text = uiState.namespace) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = AppIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = appBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            if (uiState.service != null) {
                MediumExtendedFloatingActionButton(
                    onClick = { onAction(ServiceDetailUiAction.ShowPortForwardDialog(true)) },
                    modifier = Modifier.aboveSnackbar(),
                    icon = { Icon(AppIcons.Outlined.SwapHoriz, contentDescription = null) },
                    text = { Text("Port Forward") },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        },
    ) { innerPadding ->
        RefreshableBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { onAction(ServiceDetailUiAction.Refresh) },
            appBarScrollConnection = scrollBehavior.nestedScrollConnection,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.excludingBottom()),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    uiState.isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppLoadingIndicator()
                        }
                    }

                    uiState.errorMessage != null && uiState.service == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = uiState.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                OutlinedButton(
                                    onClick = { onAction(ServiceDetailUiAction.Refresh) },
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp),
                                    shapes = ButtonDefaults.shapes(),
                                ) {
                                    Text(
                                        text = "Retry",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }

                    else -> uiState.service?.let { service ->
                        ServiceDetailContent(
                            service = service,
                            staleNotice = uiState.staleNotice,
                            forwards = portForwardUiState.forwards,
                            onPortForwardAction = onPortForwardAction,
                            bottomInset = innerPadding.calculateBottomPadding(),
                            modifier = Modifier.fillMaxSize(),
                            events = {
                                EventsAccordion(
                                    events = uiState.events,
                                    onRetry = { onAction(ServiceDetailUiAction.LoadEvents) },
                                )
                            },
                        ) {
                            PodsAccordion(
                                pods = uiState.pods,
                                onLoad = { onAction(ServiceDetailUiAction.LoadPods) },
                                onOpen = onOpenPod,
                                onRetry = { onAction(ServiceDetailUiAction.LoadPods) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.showPortForwardDialog && uiState.service != null) {
        ServicePortForwardDialog(
            service = uiState.service,
            uiState = portForwardUiState,
            onStart = onPortForwardStart,
            onDismissError = onPortForwardDismissError,
            onDismiss = { onAction(ServiceDetailUiAction.ShowPortForwardDialog(false)) },
        )
    }
}

@Composable
private fun ServiceDetailContent(
    service: ServiceDetails,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
    forwards: List<ActivePortForwardSession> = emptyList(),
    onPortForwardAction: (PortForwardSessionsUiAction) -> Unit = {},
    staleNotice: String? = null,
    events: @Composable () -> Unit,
    pods: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .padding(bottom = 112.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AnimatedPresence(staleNotice) { notice ->
            Text(
                text = notice,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ServiceOverviewCard(
            service = service,
            modifier = Modifier.fillMaxWidth(),
        )

        AnimatedPresence(forwards.takeIf { it.isNotEmpty() }) { active ->
            ForwardedPortsSection(
                forwards = active,
                onAction = onPortForwardAction,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (service.ports.isNotEmpty()) {
            ServicePortsCard(
                ports = service.ports,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        pods()

        SegmentedListSection(title = "Selector") {
            if (service.selector.isEmpty()) {
                Text(
                    text = "No selector",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            } else {
                MetadataEntriesCard(service.selector)
            }
        }

        if (service.externalIPs.isNotEmpty()) {
            ServiceExternalIpsCard(
                externalIPs = service.externalIPs,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        ObjectMetadataCard(
            labels = service.labels,
            annotations = service.annotations,
            modifier = Modifier.fillMaxWidth(),
        )

        events()
    }
}

@PreviewScreenSizes
@Composable
private fun ServiceDetailScreenPreview() {
    KubeNexusTheme {
        ServiceDetailScreen(
            uiState = ServiceDetailUiState(
                serviceName = "web-frontend",
                namespace = "default",
                isLoading = false,
                service = ServiceDetails(
                    name = "web-frontend",
                    namespace = "default",
                    creationTimestampMillis = System.currentTimeMillis(),
                    type = "NodePort",
                    clusterIP = "10.96.0.42",
                    clusterIPs = listOf("10.96.0.42"),
                    externalIPs = listOf("203.0.113.7"),
                    selector = mapOf("app" to "web"),
                    ports = listOf(
                        ServicePortDetail(
                            port = 80,
                            targetPort = 8080,
                            nodePort = 31580,
                            protocol = "TCP",
                            name = "http",
                        ),
                    ),
                    labels = mapOf("app" to "web"),
                    annotations = emptyMap(),
                    events = listOf(
                        K8sEventSummary(
                            type = "Normal",
                            reason = "Created",
                            message = "Service created",
                            count = 1,
                            lastTimestampMillis = System.currentTimeMillis(),
                        ),
                    ),
                ),
            ),
            onAction = {},
            onNavigateBack = {},
        )
    }
}
