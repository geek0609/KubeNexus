package dev.hridaya.kubenexus.domain.create

import org.junit.Assert.assertEquals
import org.junit.Test

class ServiceDraftTest {

    private val valid = ServiceDraft(
        name = "web-svc",
        namespace = "web",
        selectorApp = "nginx",
        port = "80",
        targetPort = "8080",
        serviceType = "NodePort",
    )

    @Test
    fun `everything but the type must be filled in`() {
        assertEquals(emptyMap<String, String>(), valid.validate())
        assertEquals(
            setOf("name", "namespace", "selectorApp", "port", "targetPort"),
            ServiceDraft(namespace = "").validate().keys,
        )
    }

    @Test
    fun `the selector is a label value, which is not a dns name`() {
        listOf("Web.Frontend", "MyApp", "my_app", "web.v2", "42-web", "a".repeat(63)).forEach {
            assertEquals(it, emptyMap<String, String>(), valid.copy(selectorApp = it).validate())
        }
        listOf("-web", "web-", "web frontend", "web/frontend", "a".repeat(64)).forEach {
            assertEquals(it, setOf("selectorApp"), valid.copy(selectorApp = it).validate().keys)
        }
    }

    @Test
    fun `both ports must be ports`() {
        assertEquals(
            mapOf(
                "port" to "Port must be between 1 and 65535",
                "targetPort" to "Target port must be a whole number",
            ),
            valid.copy(port = "0", targetPort = "http").validate(),
        )
    }

    @Test
    fun `only the offered types are valid`() {
        ServiceDraft.TYPES.forEach {
            assertEquals(it, emptyMap<String, String>(), valid.copy(serviceType = it).validate())
        }
        assertEquals(
            mapOf("serviceType" to "Type must be one of ClusterIP, NodePort, LoadBalancer"),
            valid.copy(serviceType = "ExternalName").validate(),
        )
    }

    @Test
    fun `the manifest is rendered exactly`() {
        assertEquals(
            """
            apiVersion: v1
            kind: Service
            metadata:
              name: web-svc
              namespace: web
              labels:
                app: web-svc
            spec:
              selector:
                app: nginx
              type: NodePort
              ports:
                - port: 80
                  targetPort: 8080

            """.trimIndent(),
            valid.manifest(),
        )
    }
}
