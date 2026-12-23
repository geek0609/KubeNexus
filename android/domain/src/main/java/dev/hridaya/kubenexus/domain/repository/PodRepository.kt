package dev.hridaya.kubenexus.domain.repository

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.ContainerRef
import dev.hridaya.kubenexus.domain.model.PodMetricSample
import dev.hridaya.kubenexus.domain.model.TerminalListener
import dev.hridaya.kubenexus.domain.model.TerminalSession
import kotlinx.coroutines.flow.Flow

/**
 * Pod behavior that has no generic counterpart: metrics, logs and exec.
 * Listing, describing, creating and deleting pods go through [ResourceRepository].
 */
interface PodRepository {

    /**
     * Usage for a single pod. Preferred over [getPodMetrics] when polling one
     * pod, since it does not transfer usage for the whole namespace.
     */
    suspend fun getSinglePodMetrics(
        clusterId: String?,
        namespace: String,
        podName: String,
    ): Result<PodMetricSample?>

    suspend fun getPodLogs(
        clusterId: String?,
        namespace: String,
        podName: String,
        containerName: String? = null,
        tailLines: Long? = null,
    ): Result<String>

    fun streamPodLogs(
        clusterId: String?,
        namespace: String,
        podName: String,
        containerName: String? = null,
        tailLines: Long? = null,
    ): Flow<String>

    /** Runs [command], usually a shell, in [container] with a terminal attached. */
    suspend fun startExecSession(
        clusterId: String?,
        container: ContainerRef,
        command: String,
        listener: TerminalListener,
    ): Result<TerminalSession>
}
