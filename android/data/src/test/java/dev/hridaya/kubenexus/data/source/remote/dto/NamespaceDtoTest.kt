package dev.hridaya.kubenexus.data.source.remote.dto

import org.junit.Assert.assertEquals
import org.junit.Test

class NamespaceDtoTest {

    @Test
    fun `namespace phase is carried through rather than assumed Active`() {
        val json = """
            {
              "apiVersion": "v1",
              "kind": "NamespaceList",
              "items": [
                {
                  "metadata": { "name": "default", "creationTimestamp": "2026-08-01T00:00:00Z" },
                  "status": { "phase": "Active" }
                },
                {
                  "metadata": { "name": "doomed", "creationTimestamp": "2026-08-20T00:00:00Z" },
                  "status": { "phase": "Terminating" }
                }
              ]
            }
        """.trimIndent()

        val namespaces =
            K8sJson.decodeFromString<NamespaceListDto>(json).items.map { it.toNamespace() }

        assertEquals(2, namespaces.size)
        assertEquals("Active", namespaces[0].status)
        assertEquals("Terminating", namespaces[1].status)
        assertEquals("doomed", namespaces[1].name)
    }

    @Test
    fun `namespace without a phase falls back to Active`() {
        val json = """{"items":[{"metadata":{"name":"legacy"}}]}"""

        val namespace = K8sJson.decodeFromString<NamespaceListDto>(json).items.single().toNamespace()

        assertEquals("Active", namespace.status)
    }
}
