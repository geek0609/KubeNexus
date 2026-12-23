package dev.hridaya.kubenexus.presentation.resources.kinds

import dev.hridaya.kubenexus.domain.resources.ArgoApplicationSummary
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArgoApplicationsPresentationTest {

    private fun rowOf(health: String?, sync: String?) = ArgoApplicationsPresentation.row(
        ArgoApplicationSummary(
            id = "argocd_guestbook",
            name = "guestbook",
            namespace = "argocd",
            healthStatus = health,
            syncStatus = sync,
            creationTimestampMillis = null,
        ),
    )

    @Test
    fun `health is the row's shape and sync its badge`() {
        val row = rowOf("Healthy", "OutOfSync")

        assertEquals(StatusTone.Healthy, row.status)
        assertEquals("Healthy", row.statusLabel)
        assertEquals("Out of sync", row.badge)
    }

    @Test
    fun `every health argo cd reports has a tone`() {
        assertEquals(
            listOf(
                StatusTone.Pending,
                StatusTone.Failed,
                StatusTone.Warning,
                StatusTone.Unknown,
                StatusTone.Unknown,
            ),
            listOf("Progressing", "Degraded", "Missing", "Suspended", "Unknown")
                .map { rowOf(it, "Synced").status },
        )
    }

    @Test
    fun `a missing or unfamiliar status is shown as unknown`() {
        for (status in listOf(null, "Brand new")) {
            val row = rowOf(status, status)

            assertEquals(StatusTone.Unknown, row.status)
            assertEquals("Health unknown", row.statusLabel)
            assertEquals("Sync unknown", row.badge)
        }
    }

    @Test
    fun `a search finds applications by their status`() {
        val row = rowOf("Degraded", "OutOfSync")

        assertTrue(row.matches("degraded"))
        assertTrue(row.matches("out of sync"))
        assertTrue(row.matches("OutOfSync"))
        assertFalse(row.matches("healthy"))
    }
}
