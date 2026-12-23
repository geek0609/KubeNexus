package dev.hridaya.kubenexus.domain.repository

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.Cluster
import dev.hridaya.kubenexus.domain.model.ClusterHealth
import dev.hridaya.kubenexus.domain.model.ClusterInfo
import kotlinx.coroutines.flow.Flow

interface ClusterRepository {
    fun getClustersStream(): Flow<List<Cluster>>
    fun getActiveClusterStream(): Flow<Cluster?>
    suspend fun addCluster(
        kubeconfigRaw: String,
        customName: String?,
        setAsActive: Boolean = true
    ): Result<Cluster>

    /** The URL this kubeconfig connects to, its proxy if it has one, or null if it is not valid. */
    suspend fun connectionUrl(kubeconfigRaw: String): String?

    suspend fun setActiveCluster(id: String): Result<Unit>
    suspend fun deleteCluster(id: String): Result<Unit>

    /** Deletes cached cluster data for every cluster, keeping the clusters and credentials. */
    suspend fun clearCachedData(): Result<Unit>
    suspend fun testClusterById(id: String): Result<String>
    suspend fun checkClusterHealth(id: String): Result<ClusterHealth>

    /** Lists the cluster's nodes with their live usage. Reads only; nothing is stored. */
    suspend fun getClusterInfo(id: String): Result<ClusterInfo>
    suspend fun updateClusterName(id: String, newName: String): Result<Unit>
}
