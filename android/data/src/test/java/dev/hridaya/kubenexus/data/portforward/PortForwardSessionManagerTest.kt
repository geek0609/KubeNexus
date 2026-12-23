package dev.hridaya.kubenexus.data.portforward

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.model.PortForwardSessionStatus
import dev.hridaya.kubenexus.domain.model.PortForwardTargetKind
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PortForwardSessionManagerTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testDispatcherProvider = object : DispatcherProvider {
        override val main: CoroutineDispatcher = testDispatcher
        override val io: CoroutineDispatcher = testDispatcher
        override val default: CoroutineDispatcher = testDispatcher
        override val unconfined: CoroutineDispatcher = testDispatcher
    }

    private lateinit var fakeRepository: FakePortForwardRepository
    private lateinit var manager: PortForwardSessionManager

    @Before
    fun setUp() {
        fakeRepository = FakePortForwardRepository()
        manager = PortForwardSessionManager(
            repository = fakeRepository,
            externalScope = TestScope(testDispatcher),
            dispatcherProvider = testDispatcherProvider,
            keepAlive = object : PortForwardKeepAlive {
                override fun start() = Unit

                override fun dismiss() = Unit
            },
            undoWindow = { UNDO_MILLIS },
        )
    }

    @Test
    fun `startPodForward records a READY session, because the handle only arrives once listening`() =
        runTest(testDispatcher) {
            val result = manager.startPodForward(
                rawKubeconfig = "test-kubeconfig",
                namespace = "default",
                podName = "nginx",
                localPort = 8080,
                remotePort = 80,
                clusterId = "cluster-a",
            )

            assertTrue(result is Result.Success)
            val handleId = (result as Result.Success).data
            assertEquals("pf-1", handleId)

            val sessions = manager.sessions.value
            assertEquals(1, sessions.size)
            val session = sessions.first()
            assertEquals("pf-1", session.handleId)
            assertEquals("cluster-a", session.clusterId)
            assertEquals(PortForwardTargetKind.Pod, session.kind)
            assertEquals("default", session.namespace)
            assertEquals("nginx", session.targetName)
            assertEquals("nginx", session.podName)
            assertEquals(8080, session.localPort)
            assertEquals(80, session.remotePort)
            assertEquals(PortForwardSessionStatus.READY, session.status)
        }

    // Go reports readiness before StartPortForward returns the handle, and a tunnel that
    // dies at once can report its error before the session is recorded. Neither may be lost.
    @Test
    fun `events that arrive before the session is recorded are applied to it`() =
        runTest(testDispatcher) {
            fakeRepository.onStart = { listener ->
                listener.onPortForwardReady("pf-1", 8080)
                listener.onPortForwardError("pf-1", "pod is not running")
                listener.onPortForwardStopped("pf-1", "pod is not running")
            }

            manager.startPodForward("cfg", "default", "nginx", 8080, 80)

            val session = manager.sessions.value.single()
            assertEquals(PortForwardSessionStatus.STOPPED, session.status)
            assertEquals("pod is not running", session.message)
            advanceUntilIdle()
            assertFalse(manager.needsForegroundService.value)
        }

    @Test
    fun `events for a handle no start recorded are not kept`() = runTest(testDispatcher) {
        fakeRepository.onStart = { listener -> listener.onPortForwardStopped("pf-2", "gone") }
        manager.startPodForward("cfg", "default", "nginx", 8080, 80)

        fakeRepository.onStart = {}
        fakeRepository.nextHandleId = "pf-2"
        manager.startPodForward("cfg", "default", "nginx", 8081, 80)

        val second = manager.sessions.value.single { it.handleId == "pf-2" }
        assertEquals(PortForwardSessionStatus.READY, second.status)
    }

    @Test
    fun `the foreground service is needed while a forward is still dialing`() =
        runTest(testDispatcher) {
            var neededWhileDialing = false
            fakeRepository.onStart = {
                testDispatcher.scheduler.advanceUntilIdle()
                neededWhileDialing = manager.needsForegroundService.value
            }

            manager.startPodForward("cfg", "default", "nginx", 8080, 80)

            assertTrue(neededWhileDialing)
            advanceUntilIdle()
            assertTrue(manager.needsForegroundService.value)

            manager.stop("pf-1")
            advanceUntilIdle()
            assertFalse(manager.needsForegroundService.value)
        }

    @Test
    fun `a failed start leaves nothing active`() = runTest(testDispatcher) {
        fakeRepository.nextResult = Result.Error(AppError.Network("dial failed"))

        val result = manager.startPodForward("cfg", "default", "nginx", 8080, 80)

        assertTrue(result is Result.Error)
        assertTrue(manager.sessions.value.isEmpty())
        advanceUntilIdle()
        assertFalse(manager.needsForegroundService.value)
    }

    @Test
    fun `stopAll marks every active session stopped immediately`() = runTest(testDispatcher) {
        manager.startPodForward("cfg", "default", "nginx", 8080, 80)
        fakeRepository.nextHandleId = "pf-2"
        manager.startPodForward("cfg", "default", "redis", 6379, 6379)

        manager.stopAll()

        assertTrue(manager.sessions.value.all { it.status == PortForwardSessionStatus.STOPPED })
        advanceUntilIdle()
        assertEquals(listOf("pf-1", "pf-2"), fakeRepository.stopped.sorted())
    }

    @Test
    fun `startServiceForward registers active service session`() = runTest(testDispatcher) {
        val result = manager.startServiceForward(
            rawKubeconfig = "test-kubeconfig",
            namespace = "prod",
            serviceName = "web-svc",
            localPort = 3000,
            servicePort = 80,
            targetPodName = "web-pod-xyz",
            targetPodPort = 8080,
        )

        assertTrue(result is Result.Success)
        val session = manager.sessions.value.first()
        assertEquals(PortForwardTargetKind.Service, session.kind)
        assertEquals("prod", session.namespace)
        assertEquals("web-svc", session.targetName)
        assertEquals("web-pod-xyz", session.podName)
        assertEquals(3000, session.localPort)
        assertEquals(80, session.remotePort)
    }

    @Test
    fun `stop updates session status to STOPPED`() = runTest(testDispatcher) {
        manager.startPodForward(
            rawKubeconfig = "cfg",
            namespace = "default",
            podName = "nginx",
            localPort = 8080,
            remotePort = 80,
        )

        val stopResult = manager.stop("pf-1")
        assertTrue(stopResult is Result.Success)
        assertEquals(PortForwardSessionStatus.STOPPED, manager.sessions.value.first().status)
    }

    @Test
    fun `a stopped session is forgotten once the undo window has passed`() =
        runTest(testDispatcher) {
            manager.startPodForward("cfg", "default", "nginx", 8080, 80)
            manager.stop("pf-1")

            advanceTimeBy(UNDO_MILLIS)
            assertTrue(manager.sessions.value.single().isStopped)
            runCurrent()
            assertTrue(manager.sessions.value.isEmpty())
        }

    @Test
    fun `sessions that were not stopped by the user keep their reason and stay`() =
        runTest(testDispatcher) {
            manager.startPodForward("cfg", "default", "nginx", 8080, 80)
            fakeRepository.listener.onPortForwardError("pf-1", "pod not found")
            fakeRepository.listener.onPortForwardStopped("pf-1", "pod not found")
            fakeRepository.nextHandleId = "pf-2"
            manager.startPodForward("cfg", "default", "redis", 6379, 6379)
            manager.stopAll("time limit")
            advanceUntilIdle()

            assertEquals(
                listOf("pod not found", "time limit"),
                manager.sessions.value.map { it.message })

            manager.dismiss("pf-1")
            assertEquals("pf-2", manager.sessions.value.single().handleId)
        }

    @Test
    fun `stopping a reconnecting session clears its error, and late errors do not revive it`() =
        runTest(testDispatcher) {
            manager.startPodForward("cfg", "default", "nginx", 8080, 80)
            fakeRepository.listener.onPortForwardError("pf-1", "lost; reconnecting")
            manager.stop("pf-1")
            fakeRepository.listener.onPortForwardError("pf-1", "connection aborted")

            val session = manager.sessions.value.single()
            assertTrue(session.isStopped)
            assertNull(session.message)
        }

    // Go reports the stop from inside StopPortForward, before it returns.
    @Test
    fun `a user stop never shows as a failure while the tunnel is torn down`() =
        runTest(testDispatcher) {
            manager.startPodForward("cfg", "default", "nginx", 8080, 80)
            var duringTeardown: ActivePortForwardSession? = null
            fakeRepository.onStop = {
                fakeRepository.listener.onPortForwardStopped(it, "stopped")
                duringTeardown = manager.sessions.value.single()
            }
            manager.stop("pf-1")

            assertEquals(PortForwardSessionStatus.STOPPED, duringTeardown?.status)
            assertNull(duringTeardown?.message)
        }

    @Test
    fun `restart reopens a service forward on the same local and pod port`() =
        runTest(testDispatcher) {
            manager.startServiceForward(
                "cfg",
                "prod",
                "web-svc",
                3000,
                80,
                "web-pod",
                8080,
                "cluster-a"
            )
            val original = manager.sessions.value.single()
            manager.stop("pf-1")
            fakeRepository.nextHandleId = "pf-2"
            manager.restart("pf-1", "cfg")
            advanceUntilIdle()

            assertEquals(listOf("web-pod 3000:8080", "web-pod 3000:8080"), fakeRepository.started)
            assertEquals(original.copy(handleId = "pf-2"), manager.sessions.value.single())
            assertTrue(manager.needsForegroundService.value)
        }

    @Test
    fun `a failed restart stays listed with its error and holds nothing open`() =
        runTest(testDispatcher) {
            manager.startPodForward("cfg", "default", "nginx", 8080, 80)
            manager.stop("pf-1")
            fakeRepository.nextResult = Result.Error(AppError.Network("port in use"))
            manager.restart("pf-1", "cfg")
            advanceUntilIdle()

            val session = manager.sessions.value.single()
            assertTrue(session.isStopped)
            assertEquals("port in use", session.message)
            assertFalse(manager.needsForegroundService.value)

            manager.restart("pf-1", null)
            assertTrue(manager.sessions.value.single().isStopped)
        }

    @Test
    fun `a stop while restarting closes the tunnel the restart opens`() = runTest(testDispatcher) {
        manager.startPodForward("cfg", "default", "nginx", 8080, 80)
        manager.stop("pf-1")
        fakeRepository.nextHandleId = "pf-2"
        fakeRepository.onStart = { manager.stopAll() }
        manager.restart("pf-1", "cfg")

        assertTrue("pf-2" in fakeRepository.stopped)
        assertTrue(manager.sessions.value.single().isStopped)
    }

    @Test
    fun `a new forward takes the place of a stopped one on its local port`() =
        runTest(testDispatcher) {
            manager.startPodForward("cfg", "default", "nginx", 8080, 80)
            manager.stop("pf-1")
            fakeRepository.nextHandleId = "pf-2"
            manager.startPodForward("cfg", "default", "redis", 8080, 6379)
            advanceUntilIdle()

            assertEquals("redis", manager.sessions.value.single().targetName)
        }

    private class FakePortForwardRepository : PortForwardRepository {
        var nextHandleId = "pf-1"
        var nextResult: Result<String>? = null
        var onStart: (PortForwardListener) -> Unit = {}
        var onStop: (handleId: String) -> Unit = {}
        val started = mutableListOf<String>()
        val stopped = mutableListOf<String>()
        lateinit var listener: PortForwardListener

        override fun start(
            rawKubeconfig: String,
            namespace: String,
            podName: String,
            localPort: Int,
            remotePort: Int,
            listener: PortForwardListener,
        ): Result<String> {
            this.listener = listener
            started += "$podName $localPort:$remotePort"
            onStart(listener)
            return nextResult ?: Result.Success(nextHandleId)
        }

        override fun stop(handleId: String): Result<Unit> {
            stopped += handleId
            onStop(handleId)
            return Result.Success(Unit)
        }
    }

    private companion object {
        const val UNDO_MILLIS = 10_000L
    }
}
