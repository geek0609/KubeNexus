package dev.hridaya.kubenexus.presentation.pods.detail

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.FakeNetworkMonitor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.model.ClusterHealth
import dev.hridaya.kubenexus.domain.model.ContainerDetail
import dev.hridaya.kubenexus.domain.model.PodConditionDetail
import dev.hridaya.kubenexus.domain.model.PodDetails
import dev.hridaya.kubenexus.domain.model.PodEventDetail
import dev.hridaya.kubenexus.domain.model.PodStatus
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.domain.usecase.DeleteResourceUseCase
import dev.hridaya.kubenexus.presentation.logs.LogsUiAction
import dev.hridaya.kubenexus.presentation.testing.FakePodRepository
import dev.hridaya.kubenexus.presentation.testing.logReadersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Why not [kotlinx.coroutines.test.advanceUntilIdle]: open-ended work such as a
 * followed log stream (and metrics polling, once the screen starts it) never
 * finishes, so idle-based waiting would hang.
 *
 * Every test therefore:
 *  1. advances virtual time in fixed slices ([idleNow]) - bounded, deterministic;
 *  2. cancels viewModelScope in a finally INSIDE the test body, so runTest's own
 *     end-of-test quiescence check finds an empty scheduler instead of waiting
 *     on the immortal poller.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PodDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testDispatcherProvider = TestDispatcherProvider(testDispatcher)

    private lateinit var fakeClusterRepository: FakeClusterRepository
    private lateinit var fakePodRepository: FakePodRepository
    private val resources = FakeResourceRepository()
    private val network = FakeNetworkMonitor()
    private lateinit var viewModel: PodDetailViewModel

    private fun fetchedContainers() = fakePodRepository.fetches.map { it.container.container }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeClusterRepository = FakeClusterRepository()
        fakePodRepository = FakePodRepository()
        resources.givenDescribe(
            ResourceKinds.Pods,
            Result.Success(podDetails("test-pod-1", "default"))
        )
        val activeCluster =
            activeClusterOf(testDispatcher, fakeClusterRepository, network = network)
        viewModel = PodDetailViewModel(
            podName = "test-pod-1",
            namespace = "default",
            activeCluster = activeCluster,
            resourceRepository = resources,
            podRepository = fakePodRepository,
            deleteResource = DeleteResourceUseCase(resources),
            logReaders = logReadersOf(testDispatcher, activeCluster, fakePodRepository, network = network),
            networkMonitor = network,
            dispatcherProvider = testDispatcherProvider,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vmTest(block: suspend TestScope.() -> Unit) = runTest(testDispatcher) {
        try {
            block()
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    /**
     * Runs everything scheduled at the current virtual time, then moves time
     * forward in 1s slices (30 steps = 30s virtual). Longest real wait in the
     * ViewModel is the 500ms shell-attach delay, so this always settles the
     * pending work while guaranteeing termination despite the metrics poller.
     */
    private fun TestScope.idleNow(steps: Int = 30) {
        repeat(steps) {
            runCurrent()
            advanceTimeBy(1_000)
        }
    }

    @Test
    fun `initial load fetches pod describe details and selects default container`() =
        vmTest {
            idleNow()

            val state = viewModel.uiState.value
            assertFalse(state.isLoading)
            assertNotNull(state.podDetails)
            assertEquals("test-pod-1", state.podDetails?.name)
            assertEquals("container-app", state.selectedContainer)
            assertTrue(state.isConnected)
            assertEquals(1, state.podDetails?.containers?.size)
            assertEquals(1, state.podDetails?.conditions?.size)
            assertEquals(1, state.podDetails?.events?.size)
        }

    @Test
    fun `opening the logs tab reads the selected container`() = vmTest {
        idleNow()
        assertEquals("nobody asked for logs yet", emptyList<String?>(), fetchedContainers())

        viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.LOGS))
        idleNow()

        assertEquals(PodDetailTab.LOGS, viewModel.uiState.value.selectedTab)
        assertEquals(listOf("container-app one", "container-app two"), viewModel.logs.state.value.lines)
    }

    // "View logs" in the list opens this screen on the Logs tab, before anything is loaded.
    // Without a name the server refuses pods with several containers.
    @Test
    fun `logs opened before the pod is described wait for its container`() = vmTest {
        viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.LOGS))
        idleNow()

        assertEquals(listOf("container-app"), fetchedContainers())
    }

    @Test
    fun `logs of a pod that cannot be described are still asked for`() {
        resources.givenDescribe(ResourceKinds.Pods, Result.Error(AppError.Forbidden("no pods for you")))
        vmTest {
            viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.LOGS))
            idleNow()

            assertEquals(listOf<String?>(null), fetchedContainers())
        }
    }

    @Test
    fun `switching tab to TERMINAL updates selected tab`() = vmTest {
        idleNow()

        viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.TERMINAL))
        idleNow()

        assertEquals(PodDetailTab.TERMINAL, viewModel.uiState.value.selectedTab)
    }

    @Test
    fun `interactive terminal attaches the first available shell and stops`() = vmTest {
        idleNow()

        viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
        idleNow()
        assertTrue(viewModel.uiState.value.isTerminalActive)
        assertEquals("bash", viewModel.uiState.value.activeShellCommand)
        assertEquals(listOf("/bin/bash"), fakePodRepository.execCommands)

        viewModel.onAction(PodDetailUiAction.StopInteractiveTerminal)
        idleNow()
        assertFalse(viewModel.uiState.value.isTerminalActive)
        assertEquals("Terminal disconnected", viewModel.uiState.value.terminalNotice)
        assertTrue(fakePodRepository.sessions.single().closed)
    }

    // With direct exec, a missing shell is reported by the container runtime.
    @Test
    fun `a missing shell falls back to the next one and closes the failed session`() = vmTest {
        idleNow()
        fakePodRepository.missingShells += listOf("/bin/bash", "/bin/sh")

        viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
        idleNow()

        val state = viewModel.uiState.value
        assertTrue(state.isTerminalActive)
        assertEquals("sh", state.activeShellCommand)
        assertEquals(listOf("/bin/bash", "/bin/sh", "/busybox/sh"), fakePodRepository.execCommands)
        assertTrue(fakePodRepository.sessions.dropLast(1).all { it.closed })
        assertFalse(fakePodRepository.sessions.last().closed)
    }

    @Test
    fun `no available shell ends the attempt with a notice`() = vmTest {
        idleNow()
        fakePodRepository.missingShells += listOf("/bin/bash", "/bin/sh", "/busybox/sh")

        viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
        idleNow()

        val state = viewModel.uiState.value
        assertFalse(state.isTerminalActive)
        assertTrue(state.terminalNotice.orEmpty().startsWith("No shell found"))
        assertTrue(fakePodRepository.sessions.all { it.closed })
    }

    @Test
    fun `stopping while the shell is still attaching closes it and never attaches`() = vmTest {
        idleNow()

        viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
        runCurrent() // the session is open, the attach probe is still waiting
        viewModel.onAction(PodDetailUiAction.StopInteractiveTerminal)
        idleNow()

        assertFalse(viewModel.uiState.value.isTerminalActive)
        assertTrue(fakePodRepository.sessions.single().closed)
    }

    @Test
    fun `a shell that exits by itself marks the terminal inactive`() = vmTest {
        idleNow()
        viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
        idleNow()
        assertTrue(viewModel.uiState.value.isTerminalActive)

        fakePodRepository.sessions.single().remoteExit()
        idleNow()

        assertFalse(viewModel.uiState.value.isTerminalActive)
        assertEquals("Session closed", viewModel.uiState.value.terminalNotice)
    }

    // "View logs" on a container card selects it while the Describe tab is still open.
    @Test
    fun `opening the logs tab refetches when the logs belong to another container`() = vmTest {
        idleNow()
        viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.LOGS))
        idleNow()

        viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.DESCRIBE))
        viewModel.onAction(PodDetailUiAction.SelectContainer("sidecar"))
        idleNow()
        assertEquals("only an open tab is read", listOf("container-app"), fetchedContainers())

        viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.LOGS))
        idleNow()
        assertEquals(listOf("container-app", "sidecar"), fetchedContainers())
    }

    @Test
    fun `a live stream moves on to a newly selected container`() = vmTest {
        idleNow()
        viewModel.logs.onAction(LogsUiAction.ToggleStream)
        idleNow()

        viewModel.onAction(PodDetailUiAction.SelectContainer("sidecar"))
        idleNow()

        assertEquals(listOf("sidecar live"), viewModel.logs.state.value.lines)
        assertEquals(1, fakePodRepository.openStreams)
    }

    @Test
    fun `network offline updates isOnline and isContainerAttachable and closes active terminal`() =
        vmTest {
            idleNow()
            assertTrue(viewModel.uiState.value.isOnline)
            assertTrue(viewModel.uiState.value.isContainerAttachable)

            viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
            idleNow()
            assertTrue(viewModel.uiState.value.isTerminalActive)

            network.isOnline.value = false
            idleNow()

            val state = viewModel.uiState.value
            assertFalse(state.isOnline)
            assertFalse(state.isContainerAttachable)
            assertFalse(state.isTerminalActive)
            assertTrue(state.terminalNotice.orEmpty().contains("Network disconnected"))
        }

    @Test
    fun `reconnection refetches pod describe`() =
        vmTest {
            idleNow()
            network.isOnline.value = false
            idleNow()

            val describesBeforeReconnect = resources.describeCalls.size
            network.isOnline.value = true
            idleNow()
            assertTrue(viewModel.uiState.value.isOnline)
            assertNotNull(viewModel.uiState.value.podDetails)
            assertTrue(
                "reconnecting must refetch the describe",
                resources.describeCalls.size > describesBeforeReconnect,
            )
        }

    @Test
    fun `refreshDescribe when describe fails sets error and resets flags`() = vmTest {
        idleNow()

        resources.givenDescribe(
            ResourceKinds.Pods,
            Result.Error(AppError.Network("Connection refused: cannot reach cluster"))
        )
        viewModel.onAction(PodDetailUiAction.RefreshDescribe)
        idleNow()

        val state = viewModel.uiState.value
        assertFalse(state.isRefreshing)
        assertFalse(state.isLoading)
        assertEquals("Connection refused: cannot reach cluster", state.errorMessage)
    }

    @Test
    fun `unhealthy cluster health check disables container attachability`() = vmTest {
        fakeClusterRepository.healthResult = Result.Success(
            ClusterHealth(
                livez = false,
                readyz = false,
                serverVersion = "",
                statusMessage = "Not Ready",
            ),
        )
        idleNow()

        val state = viewModel.uiState.value
        assertFalse(state.isConnected)
        assertFalse(state.isContainerAttachable)
    }

    @Test
    fun `confirming delete pod succeeds and emits navigation effect`() = vmTest {
        idleNow()

        viewModel.onAction(PodDetailUiAction.ShowDeleteDialog(true))
        assertTrue(viewModel.uiState.value.showDeleteConfirmDialog)

        viewModel.onAction(PodDetailUiAction.ConfirmDeletePod)
        idleNow()

        val state = viewModel.uiState.value
        assertFalse(state.isDeletingPod)
        assertFalse(state.showDeleteConfirmDialog)
        assertEquals(
            listOf(
                PodDetailUiEffect.ShowMessage("Pod 'test-pod-1' deleted"),
                PodDetailUiEffect.NavigateBack,
            ),
            viewModel.effects.take(2).toList(),
        )
    }
}

private fun podDetails(podName: String, namespace: String) = PodDetails(
    name = podName,
    namespace = namespace,
    status = PodStatus.RUNNING,
    node = "k8s-node-1",
    ip = "10.244.0.15",
    containers = listOf(
        ContainerDetail(
            name = "container-app",
            image = "kubenexus/api:v1",
            ready = true,
            restartCount = 0,
        ),
    ),
    conditions = listOf(
        PodConditionDetail(type = "Ready", status = "True"),
    ),
    events = listOf(
        PodEventDetail(
            type = "Normal",
            reason = "Started",
            message = "Started container",
            age = "5m",
        ),
    ),
)
