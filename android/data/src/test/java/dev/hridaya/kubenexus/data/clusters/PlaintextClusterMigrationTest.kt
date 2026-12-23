package dev.hridaya.kubenexus.data.clusters

import dev.hridaya.kubenexus.core.security.AesGcmKubeconfigEncryptor
import dev.hridaya.kubenexus.data.source.local.entity.ClusterEntity
import dev.hridaya.kubenexus.data.testing.InMemoryClusterDao
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaintextClusterMigrationTest {

    private val clusterDao = InMemoryClusterDao()
    private val encryptor = AesGcmKubeconfigEncryptor(AesGcmKubeconfigEncryptor.generateKey())
    private val migration = PlaintextClusterMigration(clusterDao, encryptor)

    @Test
    fun `kubeconfigs in plain text are encrypted, and nothing else changes`() = runTest {
        val before = listOf(
            cluster("plain", rawKubeconfig = "old kubeconfig"),
            cluster("encrypted", rawKubeconfig = encryptor.encrypt("new kubeconfig")),
        )
        before.forEach { clusterDao.insertCluster(it) }

        migration.run()

        val after = before.map { clusterDao.getClusterById(it.id)!! }
        assertTrue(encryptor.isEncrypted(after.first().rawKubeconfig))
        assertEquals("old kubeconfig", encryptor.decrypt(after.first().rawKubeconfig))
        assertEquals(before.first(), after.first().copy(rawKubeconfig = "old kubeconfig"))
        assertEquals(before.last(), after.last())
    }

    private fun cluster(id: String, rawKubeconfig: String) = ClusterEntity(
        id = id,
        name = id,
        serverUrl = "https://10.0.0.1:6443",
        rawKubeconfig = rawKubeconfig,
        contextName = "context",
        userName = "user",
        namespace = "default",
        isActive = false,
        createdAt = 1000L,
    )
}
