package dev.hridaya.kubenexus.presentation.headlamp

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.headlamp.HeadlampService
import dev.hridaya.kubenexus.domain.portforward.ObservePortForwardSessionsUseCase
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionStatus
import dev.hridaya.kubenexus.domain.portforward.ResolveServiceForwardTargetUseCase
import dev.hridaya.kubenexus.domain.portforward.ServiceForwardTarget
import dev.hridaya.kubenexus.domain.portforward.StartServicePortForwardUseCase
import dev.hridaya.kubenexus.domain.resources.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ServiceDetails
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.testing.FakePortForwardSessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HeadlampViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val sessions = FakePortForwardSessionRepository()
    private val resources = FakeResourceRepository()
    private val clusters = FakeClusterRepository(
        listOf(
            FakeClusterRepository.DEFAULT_CLUSTER,
            FakeClusterRepository.DEFAULT_CLUSTER.copy(id = "c-2", isActive = false),
        ),
    )
    private val headlamp = HeadlampService("c-1", "kube-system", "headlamp", 80)
    private lateinit var viewModel: HeadlampViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        resources.givenDescribe(
            ResourceKinds.Services,
            Result.Success(
                ServiceDetails(
                    name = "headlamp",
                    namespace = "kube-system",
                    creationTimestampMillis = 1000L,
                    type = "ClusterIP",
                    clusterIP = "10.96.0.1",
                    clusterIPs = listOf("10.96.0.1"),
                    externalIPs = emptyList(),
                    selector = mapOf("k8s-app" to "headlamp"),
                    ports = listOf(
                        ServicePortDetail(
                            port = 80,
                            targetPort = 4466,
                            nodePort = null,
                            protocol = "TCP",
                            name = null,
                        ),
                    ),
                    labels = emptyMap(),
                    annotations = emptyMap(),
                ),
            ),
        )
        resources.givenList(
            ResourceKinds.Pods,
            Result.Success(listOf(Pod(id = "1", name = "headlamp-1", namespace = "kube-system"))),
        )
        viewModel = HeadlampViewModel(
            observePortForwardSessions = ObservePortForwardSessionsUseCase(sessions),
            describeResource = DescribeResourceUseCase(resources),
            resolveServiceForwardTarget = ResolveServiceForwardTargetUseCase(resources),
            startServicePortForward = StartServicePortForwardUseCase(sessions),
            activeCluster = activeClusterOf(testDispatcher, clusters),
            externalScope = TestScope(testDispatcher),
            dispatcherProvider = TestDispatcherProvider(testDispatcher),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun open(service: HeadlampService = headlamp) =
        viewModel.onAction(HeadlampUiAction.Open(service))

    private suspend fun startForward(clusterId: String = "c-1", localPort: Int = 3000) =
        sessions.start(
            clusterId = clusterId,
            namespace = "kube-system",
            serviceName = "headlamp",
            localPort = localPort,
            servicePort = 80,
            target = ServiceForwardTarget(podName = "headlamp-1", podPort = 4466),
        )

    private fun setStatus(status: PortForwardSessionStatus) =
        sessions.sessions.update { list -> list.map { it.copy(status = status) } }

    @Test
    fun `opening forwards to the service and then opens the browser`() = runTest(testDispatcher) {
        runCurrent()

        open()
        assertEquals(HeadlampUiState(opening = headlamp), viewModel.uiState.value)
        runCurrent()

        assertEquals(HeadlampUiState(url = "http://127.0.0.1:2080"), viewModel.uiState.value)
        val session = sessions.sessions.value.single()
        assertEquals("headlamp-1", session.podName)
        assertEquals(4466, session.podPort)

        viewModel.onAction(HeadlampUiAction.BrowserOpened)
        assertEquals(HeadlampUiState(), viewModel.uiState.value)
    }

    @Test
    fun `a forward already running to the service is reused`() = runTest(testDispatcher) {
        startForward()
        runCurrent()

        open()
        runCurrent()

        assertEquals("http://127.0.0.1:3000", viewModel.uiState.value.url)
        assertEquals(1, sessions.sessions.value.size)
    }

    @Test
    fun `a forward to the same service on another cluster is not reused`() =
        runTest(testDispatcher) {
            startForward(clusterId = "c-2", localPort = 2080)
            runCurrent()

            open()
            runCurrent()

            assertEquals("http://127.0.0.1:2081", viewModel.uiState.value.url)
        }

    @Test
    fun `a reconnecting forward opens the browser once it is back`() = runTest(testDispatcher) {
        startForward()
        setStatus(PortForwardSessionStatus.ERROR)
        runCurrent()

        open()
        runCurrent()
        assertEquals(headlamp, viewModel.uiState.value.opening)

        setStatus(PortForwardSessionStatus.READY)
        runCurrent()
        assertEquals("http://127.0.0.1:3000", viewModel.uiState.value.url)
        assertEquals(1, sessions.sessions.value.size)
    }

    @Test
    fun `a forward that cannot be started is reported`() = runTest(testDispatcher) {
        runCurrent()
        sessions.startError = AppError.Network("Port 2080 is in use.")

        open()
        runCurrent()

        assertEquals(HeadlampUiState(), viewModel.uiState.value)
        assertEquals(
            HeadlampUiEffect.ShowMessage("Couldn't open Headlamp. Port 2080 is in use."),
            viewModel.effects.first(),
        )
    }

    @Test
    fun `tapping twice starts one forward`() = runTest(testDispatcher) {
        runCurrent()

        open()
        open()
        runCurrent()

        assertEquals(1, sessions.sessions.value.size)
    }

    @Test
    fun `leaving while it starts keeps the forward but opens no browser`() =
        runTest(testDispatcher) {
            startForward()
            setStatus(PortForwardSessionStatus.ERROR)
            runCurrent()
            open()
            runCurrent()

            viewModel.onAction(HeadlampUiAction.StopWaiting)
            setStatus(PortForwardSessionStatus.READY)
            runCurrent()

            assertEquals(HeadlampUiState(), viewModel.uiState.value)
            assertTrue(sessions.sessions.value.single().isActive)
        }

    @Test
    fun `coming back and tapping again while it starts still starts one forward`() =
        runTest(testDispatcher) {
            runCurrent()

            open()
            viewModel.onAction(HeadlampUiAction.StopWaiting)
            open()
            runCurrent()

            assertEquals("http://127.0.0.1:2080", viewModel.uiState.value.url)
            assertEquals(1, sessions.sessions.value.size)
        }

    @Test
    fun `switching cluster while it starts opens no browser`() = runTest(testDispatcher) {
        startForward()
        setStatus(PortForwardSessionStatus.ERROR)
        runCurrent()
        open()
        runCurrent()

        clusters.setActiveCluster("c-2")
        runCurrent()
        assertNull(viewModel.uiState.value.opening)

        setStatus(PortForwardSessionStatus.READY)
        runCurrent()
        assertNull(viewModel.uiState.value.url)
    }
}
