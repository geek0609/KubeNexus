package dev.hridaya.kubenexus.presentation.deployments.logs

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.DeploymentDetails
import dev.hridaya.kubenexus.domain.model.Pod
import dev.hridaya.kubenexus.domain.model.PodMetricSample
import dev.hridaya.kubenexus.domain.model.TerminalSession
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.repository.PodRepository
import dev.hridaya.kubenexus.domain.usecase.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.GetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.usecase.GetPodLogsUseCase
import dev.hridaya.kubenexus.domain.usecase.ListResourcesUseCase
import dev.hridaya.kubenexus.domain.usecase.StreamPodLogsUseCase
import dev.hridaya.kubenexus.domain.usecase.UploadLogsUseCase
import dev.hridaya.kubenexus.presentation.pods.detail.FakeLogPasteRepository
import dev.hridaya.kubenexus.presentation.testing.FakeClusterRepository
import dev.hridaya.kubenexus.presentation.testing.FakeNetworkMonitor
import dev.hridaya.kubenexus.presentation.testing.FakeResourceRepository
import dev.hridaya.kubenexus.presentation.testing.TestDispatcherProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeploymentLogsViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val dispatchers = TestDispatcherProvider(dispatcher)
    private val resources = FakeResourceRepository()
    private val network = FakeNetworkMonitor()
    private val pods = FakePodLogs()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        givenDeployment(selector = mapOf("app" to "web"))
        resources.givenList(
            ResourceKinds.Pods,
            Result.Success(
                listOf(
                    Pod("1", "web-5d9-aaaaa", "default", containerNames = listOf("app")),
                    Pod("2", "web-5d9-bbbbb", "default", containerNames = listOf("app", "proxy")),
                ),
            ),
        )
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `fetch tags every container, and one that fails does not hide the rest`() = vmTest { vm ->
        assertEquals(
            listOf(
                "[aaaaa] app one",
                "[aaaaa] app two",
                "[bbbbb/app] app one",
                "[bbbbb/app] app two",
                "[bbbbb/proxy] Error fetching logs: waiting to start",
            ),
            vm.uiState.value.logs,
        )
        assertFalse(vm.uiState.value.isLoading)
        assertEquals(setOf<Long?>(250), pods.tails.toSet())
    }

    @Test
    fun `fetching all shares the view's line cap between containers`() = vmTest { vm ->
        pods.tails.clear()
        vm.fetch(all = true)
        settle()

        assertEquals(listOf<Long?>(1666, 1666, 1666), pods.tails)
    }

    @Test
    fun `streaming merges containers, notes one that ends, and stops with the screen`() =
        vmTest { vm ->
            vm.startStreaming()
            settle()

            assertEquals(
                setOf(
                    "[aaaaa] live",
                    "[bbbbb/app] live",
                    "[bbbbb/proxy] live",
                    "[bbbbb/proxy] [Log stream ended]",
                ),
                vm.uiState.value.logs.toSet(),
            )
            assertTrue(vm.uiState.value.isStreaming)
            assertEquals(2, pods.openStreams)

            vm.pauseStream()
            settle()
            assertEquals(0, pods.openStreams)

            vm.resumeStream()
            settle()
            assertEquals(2, pods.openStreams)

            network.isOnline.value = false
            settle()
            assertEquals(0, pods.openStreams)
            assertFalse(vm.uiState.value.isStreaming)
        }

    @Test
    fun `a single container's lines are left untagged`() {
        resources.givenList(
            ResourceKinds.Pods,
            Result.Success(
                listOf(Pod("1", "web-5d9-aaaaa", "default", containerNames = listOf("app"))),
            ),
        )
        vmTest { vm -> assertEquals(listOf("app one", "app two"), vm.uiState.value.logs) }
    }

    @Test
    fun `an empty selector reads no pods instead of the whole namespace`() {
        givenDeployment(selector = emptyMap())
        vmTest { vm ->
            assertEquals(listOf("[This deployment has no pods]"), vm.uiState.value.logs)
            assertTrue(resources.listCalls.isEmpty())
        }
    }

    private fun givenDeployment(selector: Map<String, String>) = resources.givenDescribe(
        ResourceKinds.Deployments,
        Result.Success(
            DeploymentDetails(
                name = "web",
                namespace = "default",
                creationTimestampMillis = 0L,
                desiredReplicas = 2,
                readyReplicas = 2,
                availableReplicas = 2,
                updatedReplicas = 2,
                strategyType = "RollingUpdate",
                minReadySeconds = 0,
                selectorMatchLabels = selector,
                labels = emptyMap(),
                annotations = emptyMap(),
                conditions = emptyList(),
                images = emptyList(),
                events = emptyList(),
            ),
        ),
    )

    private fun TestScope.settle() = advanceTimeBy(1_000)

    /** Cancels the ViewModel inside the test, since a followed stream never ends by itself. */
    private fun vmTest(block: suspend TestScope.(DeploymentLogsViewModel) -> Unit) =
        runTest(dispatcher) {
            val vm = DeploymentLogsViewModel(
                deploymentName = "web",
                namespace = "default",
                getActiveClusterUseCase =
                    GetActiveClusterUseCase(FakeClusterRepository(), dispatchers),
                describeResource = DescribeResourceUseCase(resources),
                listResources = ListResourcesUseCase(resources),
                getPodLogsUseCase = GetPodLogsUseCase(pods),
                streamPodLogsUseCase = StreamPodLogsUseCase(pods),
                uploadLogsUseCase = UploadLogsUseCase(FakeLogPasteRepository(), dispatchers),
                networkMonitor = network,
                dispatcherProvider = dispatchers,
            )
            try {
                settle()
                block(vm)
            } finally {
                vm.viewModelScope.cancel()
            }
        }

    /** The `proxy` container cannot be fetched, and its stream ends after one line. */
    private class FakePodLogs : PodRepository {
        val tails = mutableListOf<Long?>()
        var openStreams = 0

        override suspend fun getPodLogs(
            clusterId: String?,
            namespace: String,
            podName: String,
            containerName: String?,
            tailLines: Long?,
        ): Result<String> {
            tails += tailLines
            return if (containerName == "proxy") {
                Result.Error(AppError.Network("waiting to start"))
            } else {
                Result.Success("$containerName one\n$containerName two\n")
            }
        }

        override fun streamPodLogs(
            clusterId: String?,
            namespace: String,
            podName: String,
            containerName: String?,
            tailLines: Long?,
        ): Flow<String> = flow {
            openStreams++
            try {
                emit("live")
                if (containerName != "proxy") awaitCancellation()
            } finally {
                openStreams--
            }
        }

        override suspend fun getSinglePodMetrics(
            clusterId: String?,
            namespace: String,
            podName: String,
        ): Result<PodMetricSample?> = error("Not used")

        override suspend fun startExecSession(
            clusterId: String?,
            namespace: String,
            podName: String,
            containerName: String,
            command: String,
            onStdout: (String) -> Unit,
            onStderr: (String) -> Unit,
            onError: (String) -> Unit,
            onDone: () -> Unit,
        ): Result<TerminalSession> = error("Not used")
    }
}
