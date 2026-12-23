package dev.hridaya.kubenexus.data.repository

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.LogStreamListener
import dev.hridaya.kubenexus.domain.model.ContainerRef
import dev.hridaya.kubenexus.domain.model.PodMetricSample
import dev.hridaya.kubenexus.domain.model.TerminalListener
import dev.hridaya.kubenexus.domain.model.TerminalSession
import dev.hridaya.kubenexus.domain.repository.PodRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

class PodRepositoryImpl @Inject constructor(
    private val clusterCalls: ClusterCallRunner,
    private val nativeBridge: KubeNexusNativeBridge,
    private val dispatcherProvider: DispatcherProvider,
) : PodRepository {

    override suspend fun getSinglePodMetrics(
        clusterId: String?,
        namespace: String,
        podName: String,
    ): Result<PodMetricSample?> =
        clusterCalls.run(clusterId, "Failed to fetch metrics for pod '$podName'") { cluster ->
            nativeBridge.topPod(cluster.kubeconfig, namespace, podName)
        }

    override suspend fun getPodLogs(
        clusterId: String?,
        namespace: String,
        podName: String,
        containerName: String?,
        tailLines: Long?,
    ): Result<String> =
        clusterCalls.run(clusterId, "Failed to fetch logs for pod '$podName'") { cluster ->
            nativeBridge.getPodLogs(
                cluster.kubeconfig,
                namespace,
                podName,
                containerName,
                tailLines
            )
        }

    override fun streamPodLogs(
        clusterId: String?,
        namespace: String,
        podName: String,
        containerName: String?,
        tailLines: Long?,
    ): Flow<String> = callbackFlow {
        val cluster = when (val resolved = clusterCalls.resolve(clusterId)) {
            is Result.Success -> resolved.data
            is Result.Error -> {
                trySend("Error: ${resolved.error.message}")
                close()
                return@callbackFlow
            }
        }

        // Callbacks arrive on a native thread. trySendBlocking applies backpressure to
        // the Go reader instead of dropping lines once the channel buffer is full, and
        // fails fast once the flow is cancelled and the channel closed.
        val listener = object : LogStreamListener {
            override fun onLine(line: String) {
                trySendBlocking(line)
            }

            override fun onError(message: String) {
                trySendBlocking("[Log error] $message")
            }

            override fun onDone() {
                close()
            }
        }

        when (
            val nativeResult = nativeBridge.streamPodLogs(
                rawKubeconfig = cluster.kubeconfig,
                namespace = namespace,
                podName = podName,
                container = containerName,
                tailLines = tailLines,
                listener = listener,
            )
        ) {
            is Result.Success -> {
                val stream = nativeResult.data
                awaitClose { stream.cancel() }
            }

            is Result.Error -> {
                trySend("[Stream error] ${LogSanitizer.sanitize(nativeResult.error.message)}")
                close()
            }
        }
    }.flowOn(dispatcherProvider.io)

    override suspend fun startExecSession(
        clusterId: String?,
        container: ContainerRef,
        command: String,
        listener: TerminalListener,
    ): Result<TerminalSession> =
        clusterCalls.run(
            clusterId,
            "Failed to start exec session in pod '${container.podName}'",
        ) { cluster ->
            nativeBridge.startExecSession(cluster.kubeconfig, container, command, listener)
        }
}
