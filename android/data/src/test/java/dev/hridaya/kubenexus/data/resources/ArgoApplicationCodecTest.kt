package dev.hridaya.kubenexus.data.resources

import dev.hridaya.kubenexus.core.common.time.K8sTime
import dev.hridaya.kubenexus.data.resources.codec.ArgoApplicationCodec
import dev.hridaya.kubenexus.domain.resources.ArgoDestination
import dev.hridaya.kubenexus.domain.resources.ArgoOperation
import dev.hridaya.kubenexus.domain.resources.ArgoSource
import dev.hridaya.kubenexus.domain.resources.ArgoSyncPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArgoApplicationCodecTest {

    private val applicationJson =
        checkNotNull(javaClass.classLoader?.getResourceAsStream("argo-application.json"))
            .bufferedReader().use { it.readText() }

    private fun detailsOf(json: String) = ArgoApplicationCodec.toDetails(json, emptyList())

    @Test
    fun `a listed application carries its health and sync status`() {
        val summary = ArgoApplicationCodec.decodeObject(applicationJson).summary

        assertEquals("argocd_guestbook", summary.id)
        assertEquals("Degraded", summary.healthStatus)
        assertEquals("OutOfSync", summary.syncStatus)
    }

    @Test
    fun `an application argo cd has not looked at yet has no status`() {
        val json = """{"metadata":{"name":"new","namespace":"argocd"},"spec":{"project":""}}"""

        val summary = ArgoApplicationCodec.decodeObject(json).summary
        assertNull(summary.healthStatus)
        assertNull(summary.syncStatus)

        val details = detailsOf(json)
        assertNull(details.healthStatus)
        assertNull(details.lastOperation)
        assertNull(details.project)
        assertTrue(details.sources.isEmpty())
    }

    @Test
    fun `details describe where the application comes from and goes to`() {
        val details = detailsOf(applicationJson)

        assertEquals("Deployment is unavailable", details.healthMessage)
        assertEquals("default", details.project)
        assertEquals(
            listOf(
                ArgoSource(
                    repoUrl = "https://github.com/argoproj/argocd-example-apps",
                    path = "guestbook",
                    chart = null,
                    ref = null,
                    targetRevision = "main",
                ),
            ),
            details.sources,
        )
        assertEquals(
            ArgoDestination(
                server = "https://kubernetes.default.svc",
                clusterName = null,
                namespace = "guestbook",
            ),
            details.destination,
        )
        assertEquals(
            ArgoOperation(
                phase = "Succeeded",
                message = "successfully synced (all tasks run)",
                startedAtMillis = K8sTime.parseTimestampMillis("2024-05-01T10:01:00Z"),
                finishedAtMillis = K8sTime.parseTimestampMillis("2024-05-01T10:02:00Z"),
            ),
            details.lastOperation,
        )
    }

    @Test
    fun `details keep the generic view of the object`() {
        val manifest = detailsOf(applicationJson).manifest

        assertEquals(mapOf("team" to "web"), manifest.labels)
        assertTrue(manifest.fields!!.contains("syncPolicy"))
    }

    @Test
    fun `several sources take the place of the single one`() {
        val details = detailsOf(
            """
            {
              "metadata": {"name": "multi", "namespace": "argocd"},
              "spec": {
                "source": {"repoURL": "ignored"},
                "sources": [
                  {"repoURL": "https://charts.example.com", "chart": "redis", "targetRevision": "1.2.3"},
                  {"repoURL": "https://git.example.com/values", "ref": "values"}
                ]
              }
            }
            """.trimIndent(),
        )

        assertEquals(listOf("redis", null), details.sources.map { it.chart })
        assertEquals(listOf(null, "values"), details.sources.map { it.ref })
        assertEquals(listOf("1.2.3", null), details.sources.map { it.targetRevision })
    }

    @Test
    fun `details carry what a sync needs`() {
        val details = detailsOf(applicationJson)

        assertEquals("4242", details.resourceVersion)
        assertFalse(details.operationInProgress)
        assertFalse(details.isDeleting)
        assertEquals(
            ArgoSyncPolicy(
                syncOptions = listOf("CreateNamespace=true"),
                retry = """{"limit":5,"backoff":{"duration":"5s","factor":2,"maxDuration":"3m"}}""",
            ),
            details.syncPolicy,
        )
    }

    @Test
    fun `an operation that was asked for is in progress until argo cd removes it`() {
        val details = detailsOf(
            """{"metadata":{"name":"busy"},"operation":{"sync":{}},"spec":{"syncPolicy":null}}""",
        )

        assertTrue(details.operationInProgress)
        assertEquals(ArgoSyncPolicy(), details.syncPolicy)
    }
}
