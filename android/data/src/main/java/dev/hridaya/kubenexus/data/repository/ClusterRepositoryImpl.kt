package dev.hridaya.kubenexus.data.repository

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.KubeconfigEncryptor
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.data.kubeconfig.ClusterConnectionTester
import dev.hridaya.kubenexus.data.kubeconfig.KubeconfigParser
import dev.hridaya.kubenexus.data.mapper.toDomain
import dev.hridaya.kubenexus.data.mapper.toEntity
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.source.local.dao.ClusterDao
import dev.hridaya.kubenexus.data.source.remote.dto.buildClusterInfo
import dev.hridaya.kubenexus.domain.model.Cluster
import dev.hridaya.kubenexus.domain.model.ClusterHealth
import dev.hridaya.kubenexus.domain.model.ClusterInfo
import dev.hridaya.kubenexus.domain.model.ClusterStatus
import dev.hridaya.kubenexus.domain.model.resource.ResourceType
import dev.hridaya.kubenexus.domain.repository.ClusterRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

class ClusterRepositoryImpl @Inject constructor(
    private val clusterDao: ClusterDao,
    private val connectionTester: ClusterConnectionTester,
    private val nativeBridge: KubeNexusNativeBridge,
    private val encryptor: KubeconfigEncryptor,
    private val dispatcherProvider: DispatcherProvider,
) : ClusterRepository {

    override fun getClustersStream(): Flow<List<Cluster>> {
        return clusterDao.observeClusters()
            .map { list -> list.map { it.toDomain(encryptor) } }
            .flowOn(dispatcherProvider.io)
    }

    override fun getActiveClusterStream(): Flow<Cluster?> {
        return clusterDao.observeActiveCluster()
            .map { it?.toDomain(encryptor) }
            .flowOn(dispatcherProvider.io)
    }

    override suspend fun addCluster(
        kubeconfigRaw: String,
        customName: String?,
        setAsActive: Boolean
    ): Result<Cluster> = guarded(unknown("Failed to add cluster due to unknown error.")) {
        val parsed = KubeconfigParser.parse(kubeconfigRaw, customName)
        connectionTester.testConnection(parsed)

        val clusterId = UUID.randomUUID().toString()
        val newCluster = Cluster(
            id = clusterId,
            name = parsed.clusterName,
            serverUrl = parsed.serverUrl,
            contextName = parsed.contextName,
            userName = parsed.userName,
            namespace = parsed.namespace,
            isActive = setAsActive,
            createdAt = System.currentTimeMillis(),
            lastConnectedAt = System.currentTimeMillis(),
            status = ClusterStatus.CONNECTED,
        )

        clusterDao.addCluster(newCluster.toEntity(parsed.rawKubeconfig, encryptor))

        Result.Success(newCluster)
    }

    override suspend fun connectionUrl(kubeconfigRaw: String): String? =
        withContext(dispatcherProvider.io) {
            runCatching { KubeconfigParser.parse(kubeconfigRaw) }.getOrNull()
                ?.let { it.proxyUrl ?: it.serverUrl }
        }

    override suspend fun setActiveCluster(id: String): Result<Unit> = guarded(
        toError = unknown("Failed to switch active cluster."),
        onError = { clusterDao.updateStatus(id, ClusterStatus.ERROR.name, null) },
    ) {
        val clusterEntity = clusterDao.getClusterById(id)
            ?: return@guarded Result.Error(AppError.Unknown("Cluster with ID '$id' not found."))

        val decryptedKubeconfig = encryptor.decryptOrEmpty(clusterEntity.rawKubeconfig)
        val parsed = KubeconfigParser.parse(decryptedKubeconfig, clusterEntity.name)
        connectionTester.testConnection(parsed)

        // Opportunistic migration if this record was still stored as plaintext
        if (!encryptor.isEncrypted(clusterEntity.rawKubeconfig)) {
            val encrypted = encryptor.encrypt(clusterEntity.rawKubeconfig)
            clusterDao.updateCluster(clusterEntity.copy(rawKubeconfig = encrypted))
        }

        clusterDao.setActiveCluster(id)
        clusterDao.updateStatus(id, ClusterStatus.CONNECTED.name, System.currentTimeMillis())

        Result.Success(Unit)
    }

    override suspend fun deleteCluster(id: String): Result<Unit> =
        guarded(prefixed("Failed to delete cluster")) {
            val kubeconfig = clusterDao.getClusterById(id)
                ?.let { encryptor.decryptOrEmpty(it.rawKubeconfig) }
            // Removes the cached workloads, namespaces, discovery, explains and
            // OpenAPI schema blob along with the cluster row.
            clusterDao.deleteClusterWithCachedData(id)
            kubeconfig?.let(nativeBridge::forgetClient)
            Result.Success(Unit)
        }

    override suspend fun clearCachedData(): Result<Unit> = guarded(
        { message, _ -> AppError.Database("Failed to clear cached data: $message") },
    ) {
        clusterDao.clearCachedData()
        Result.Success(Unit)
    }

    override suspend fun testClusterById(id: String): Result<String> = guarded(
        toError = unknown("Connection test failed."),
        onError = { clusterDao.updateStatus(id, ClusterStatus.ERROR.name, null) },
    ) {
        val clusterEntity = clusterDao.getClusterById(id)
            ?: return@guarded Result.Error(AppError.Unknown("Cluster with ID '$id' not found."))
        val decryptedKubeconfig = encryptor.decryptOrEmpty(clusterEntity.rawKubeconfig)
        val parsed = KubeconfigParser.parse(decryptedKubeconfig, clusterEntity.name)
        val info = connectionTester.testConnection(parsed)
        clusterDao.updateStatus(id, ClusterStatus.CONNECTED.name, System.currentTimeMillis())
        Result.Success(info)
    }

    override suspend fun checkClusterHealth(id: String): Result<ClusterHealth> =
        guarded(unknown("Health check failed.")) {
            val clusterEntity = clusterDao.getClusterById(id)
                ?: return@guarded Result.Error(AppError.Unknown("Cluster with ID '$id' not found."))
            nativeBridge.checkHealth(encryptor.decryptOrEmpty(clusterEntity.rawKubeconfig))
        }

    override suspend fun getClusterInfo(id: String): Result<ClusterInfo> =
        guarded(unknown("Failed to load cluster information.")) {
            val entity = clusterDao.getClusterById(id)
                ?: return@guarded Result.Error(AppError.NotFound("Cluster '$id' not found"))
            val kubeconfig = encryptor.decryptOrEmpty(entity.rawKubeconfig)

            val nodes = when (val result = nativeBridge.listResources(kubeconfig, NODES, "")) {
                is Result.Success -> result.data
                is Result.Error -> return@guarded result
            }
            // Both are best effort: a cluster without a metrics server, or a user who may not
            // list every pod, still gets the node list.
            val metrics = nativeBridge.listResources(kubeconfig, NODE_METRICS, "").getOrNull()
            val pods = nativeBridge.listResources(kubeconfig, PODS, "").getOrNull()
            Result.Success(buildClusterInfo(nodes, metrics, pods))
        }

    override suspend fun updateClusterName(id: String, newName: String): Result<Unit> =
        guarded(prefixed("Failed to update cluster name")) {
            require(newName.isNotBlank()) { "Cluster name cannot be blank." }
            clusterDao.updateClusterName(id, newName.trim())
            Result.Success(Unit)
        }

    /** Encrypts kubeconfigs stored by versions that kept them in plain text. */
    suspend fun migratePlaintextClusters(): Result<Int> =
        guarded(prefixed("Failed to migrate plaintext clusters")) {
            var migratedCount = 0
            for (entity in clusterDao.getAllClusters()) {
                if (!encryptor.isEncrypted(entity.rawKubeconfig)) {
                    val encryptedKubeconfig = encryptor.encrypt(entity.rawKubeconfig)
                    clusterDao.updateCluster(entity.copy(rawKubeconfig = encryptedKubeconfig))
                    migratedCount++
                }
            }
            Result.Success(migratedCount)
        }

    /**
     * Runs [block] on the IO dispatcher. Any failure other than cancellation becomes a
     * [Result.Error] built by [toError] from the sanitized message, after [onError] runs.
     */
    private suspend inline fun <T> guarded(
        crossinline toError: (message: String, cause: Throwable) -> AppError,
        crossinline onError: suspend () -> Unit,
        crossinline block: suspend () -> Result<T>,
    ): Result<T> = withContext(dispatcherProvider.io) {
        try {
            block()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            onError()
            Result.Error(toError(LogSanitizer.sanitize(t.message), t))
        }
    }

    private suspend inline fun <T> guarded(
        crossinline toError: (message: String, cause: Throwable) -> AppError,
        crossinline block: suspend () -> Result<T>,
    ): Result<T> = guarded(toError, onError = {}, block = block)

    private fun unknown(fallback: String): (String, Throwable) -> AppError =
        { message, cause -> AppError.Unknown(message.ifEmpty { fallback }, cause) }

    private fun prefixed(prefix: String): (String, Throwable) -> AppError =
        { message, cause -> AppError.Unknown("$prefix: $message", cause) }
}

private val NODES = ResourceType(
    group = "",
    version = "v1",
    plural = "nodes",
    kind = "Node",
    namespaced = false,
)
private val NODE_METRICS = ResourceType(
    group = "metrics.k8s.io",
    version = "v1beta1",
    plural = "nodes",
    kind = "NodeMetrics",
    namespaced = false,
)
private val PODS = ResourceType(group = "", version = "v1", plural = "pods", kind = "Pod")
