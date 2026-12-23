package dev.hridaya.kubenexus.domain.create

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeploymentDraftTest {

    private val valid = DeploymentDraft(
        name = "nginx",
        namespace = "web",
        image = "nginx:1.27",
        replicas = "3",
        containerPort = "8080",
    )

    private val deployment = """
        apiVersion: apps/v1
        kind: Deployment
        metadata:
          name: nginx
          namespace: web
          labels:
            app: nginx
        spec:
          replicas: 3
          selector:
            matchLabels:
              app: nginx
          template:
            metadata:
              labels:
                app: nginx
            spec:
              containers:
                - name: nginx
                  image: nginx:1.27
                  ports:
                    - containerPort: 8080

    """.trimIndent()

    @Test
    fun `replicas and the container port start filled in, the rest is required`() {
        assertEquals(emptyMap<String, String>(), valid.validate())
        assertEquals(
            setOf("name", "namespace", "image"),
            DeploymentDraft(namespace = "").validate().keys,
        )
        assertEquals(
            mapOf(
                "replicas" to "Replicas is required",
                "containerPort" to "Container port is required",
            ),
            valid.copy(replicas = "", containerPort = "").validate(),
        )
    }

    @Test
    fun `replicas must stay within range`() {
        listOf("1", "500").forEach {
            assertEquals(it, emptyMap<String, String>(), valid.copy(replicas = it).validate())
        }
        listOf("0", "501", "two").forEach {
            assertEquals(it, setOf("replicas"), valid.copy(replicas = it).validate().keys)
        }
    }

    @Test
    fun `the service port only counts when there is a service`() {
        val withoutPort = valid.copy(servicePort = "0")

        assertEquals(emptyMap<String, String>(), withoutPort.validate())
        assertEquals(
            mapOf("servicePort" to "Service port must be between 1 and 65535"),
            withoutPort.copy(serviceType = "ClusterIP").validate(),
        )
        assertEquals(
            setOf("serviceType"),
            valid.copy(serviceType = "LoadBalancer").validate().keys,
        )
    }

    @Test
    fun `the manifest is rendered exactly`() {
        assertEquals(deployment, valid.manifest())
    }

    @Test
    fun `a service follows the deployment and selects its pods`() {
        assertEquals(
            deployment + """
            ---
            apiVersion: v1
            kind: Service
            metadata:
              name: nginx
              namespace: web
              labels:
                app: nginx
            spec:
              selector:
                app: nginx
              type: NodePort
              ports:
                - port: 80
                  targetPort: 8080

            """.trimIndent(),
            valid.copy(serviceType = "NodePort", servicePort = "80").manifest(),
        )
    }

    // YAML 1.1 reads plain `yes` as a boolean and `123` as a number, which the API server
    // then rejects ("missing metadata.name") or misroutes. They must be emitted as strings.
    @Test
    fun `names YAML would coerce are emitted as strings`() {
        val manifest = valid.copy(name = "yes", namespace = "123").manifest()

        assertTrue("  name: \"yes\"\n" in manifest)
        assertTrue("  namespace: \"123\"\n" in manifest)
        assertTrue("app: \"yes\"\n" in manifest)
    }
}
