package dev.hridaya.kubenexus.data.nativebridge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NativeBridgeJsonParserTest {

    private lateinit var parser: NativeBridgeJsonParser

    @Before
    fun setUp() {
        parser = NativeBridgeJsonParser()
    }

    private fun loadFixture(name: String): String =
        javaClass.classLoader?.getResourceAsStream(name)!!.bufferedReader().readText()

    private fun definitions(fixture: String) = parser.parseDefinitions(loadFixture(fixture))!!

    @Test
    fun `parseAPIResources returns empty list for blank input`() {
        assertTrue(parser.parseAPIResources("").isEmpty())
        assertTrue(parser.parseAPIResources("   ").isEmpty())
    }

    @Test
    fun `parseAPIResources splits groupVersion, dedupes and sorts core first`() {
        val resources = parser.parseAPIResources(loadFixture("api-resources.json"))

        assertEquals(4, resources.size)

        // Core group first, then by group, names sorted inside each.
        assertEquals(
            listOf("v1/nodes", "v1/pods", "apps/v1/deployments", "apps/v1/pods"),
            resources.map { "${it.groupVersion}/${it.name}" },
        )
        assertEquals("apps", resources[2].group)
        assertEquals("v1", resources[2].version)

        val corePods = resources.first { it.name == "pods" }
        assertEquals("", corePods.group)
        assertEquals("v1", corePods.version)
        assertEquals("pod", corePods.singularName)
        assertTrue(corePods.namespaced)
        assertEquals(listOf("po"), corePods.shortNames)
        assertEquals(listOf("all"), corePods.categories)

        val nodes = resources.first { it.name == "nodes" }
        assertFalse(nodes.namespaced)
        assertEquals("Node", nodes.kind)
    }

    @Test
    fun `parseAPIResources hides entries without verbs`() {
        val payload =
            """[{"groupVersion":"v1","resources":[{"name":"ghosts","kind":"Ghost","verbs":[]}]}]"""

        assertTrue(parser.parseAPIResources(payload).isEmpty())
    }

    @Test
    fun `parseAPIResources drops repeated entries within a group version`() {
        val payload = loadFixture("api-resources-duplicates.json")

        assertEquals(1, parser.parseAPIResources(payload).size)
    }

    @Test
    fun `findDefinition matches singular and plural against schema GVKs`() {
        val schema = definitions("openapi-pod-schema.json")

        val pod = parser.findDefinition(schema, "pod", "", NOW)!!
        assertEquals("Pod", pod.kind)
        assertEquals("", pod.group)
        assertEquals("v1", pod.version)
        assertEquals("v1", pod.groupVersion)
        assertEquals("Pod is a collection of containers.", pod.description)
        assertEquals(NOW, pod.lastUpdated)

        // Fields come out sorted by name; $ref maps to its last path segment;
        // format rides along in parentheses; required comes from the schema.
        assertEquals(
            listOf("apiVersion", "restartPolicy", "status", "terminationGracePeriodSeconds"),
            pod.fields.map { it.name },
        )
        val status = pod.fields.first { it.name == "status" }
        assertEquals("PodStatus", status.type)
        assertFalse(status.required)
        assertTrue(pod.fields.first { it.name == "apiVersion" }.required)
        assertEquals(
            "integer (int64)",
            pod.fields.first { it.name == "terminationGracePeriodSeconds" }.type
        )

        val podsPlural = parser.findDefinition(schema, "pods", "v1", NOW)!!
        assertEquals("Pod", podsPlural.kind)
    }

    @Test
    fun `findDefinitionByGVK matches exact GVK regardless of pluralization`() {
        val schema = definitions("openapi-schema-test.json")

        val policy = parser.findDefinitionByGVK(schema, "kyverno.io", "v1", "Policy", NOW)
        assertEquals("Policy", policy?.kind)
        assertEquals("Kyverno policy rule set.", policy?.description)

        // The heuristic finder only knows singular+s, so irregular plurals
        // require the discovery-driven GVK path.
        assertNull(parser.findDefinition(schema, "policies", "kyverno.io/v1", NOW))
    }

    @Test
    fun `findDefinition uses groupVersion to disambiguate`() {
        val schema = definitions("openapi-pod-multiversion.json")

        assertEquals(
            "Something pod.",
            parser.findDefinition(schema, "pod", "something/v2", NOW)!!.description,
        )
        assertEquals(
            "Core pod.",
            parser.findDefinition(schema, "pod", "v1", NOW)!!.description,
        )
    }

    @Test
    fun `parseDefinitions returns the definitions map or null`() {
        val schema = loadFixture("openapi-pod-schema.json")

        val definitions = parser.parseDefinitions(schema)
        assertNotNull(definitions)
        assertTrue(definitions!!.has("io.k8s.api.core.v1.Pod"))

        assertNull(parser.parseDefinitions(""))
        assertNull(parser.parseDefinitions("   "))
        assertNull(parser.parseDefinitions("""{"paths":{}}"""))
    }

    @Test
    fun `a definition the schema lacks is null`() {
        val definitions = definitions("openapi-pod-schema.json")

        assertNull(parser.findDefinitionByGVK(definitions, "acme.io", "v1", "Widget", NOW))
        assertNull(parser.findDefinition(definitions, "widgets", "acme.io/v1", NOW))
        // A blank kind cannot be resolved by GVK.
        assertNull(parser.findDefinitionByGVK(definitions, "", "v1", "", NOW))
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
