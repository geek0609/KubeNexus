package dev.hridaya.kubenexus.domain.create

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PodDraftTest {

    private val valid = PodDraft(
        name = "nginx",
        namespace = "web",
        image = "nginx:1.27",
        containerPort = "8080",
    )

    @Test
    fun `the name, namespace and image are required`() {
        assertEquals(emptyMap<String, String>(), valid.validate())
        assertEquals(
            setOf("name", "namespace", "image"),
            PodDraft(namespace = "").validate().keys,
        )
    }

    @Test
    fun `the port is optional but must be a port`() {
        assertEquals(emptyMap<String, String>(), valid.copy(containerPort = "").validate())
        listOf("0", "65536", "http").forEach { port ->
            assertEquals(port, setOf("containerPort"), valid.copy(containerPort = port).validate().keys)
        }
    }

    @Test
    fun `the manifest is rendered exactly`() {
        assertEquals(
            """
            apiVersion: v1
            kind: Pod
            metadata:
              name: nginx
              namespace: web
              labels:
                app: nginx
            spec:
              containers:
                - name: nginx
                  image: nginx:1.27
                  ports:
                    - containerPort: 8080

            """.trimIndent(),
            valid.manifest(),
        )
    }

    @Test
    fun `without a port the manifest has no ports block`() {
        assertFalse("ports" in valid.copy(containerPort = " ").manifest())
    }
}
