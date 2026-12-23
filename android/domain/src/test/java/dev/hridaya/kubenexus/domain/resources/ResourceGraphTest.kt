package dev.hridaya.kubenexus.domain.resources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceGraphTest {

    private val objects = mutableMapOf<ResourceType, MutableList<KubeObjectSummary>>()

    private fun given(
        kind: ResourceKind<*, *>,
        name: String,
        links: ObjectLinks = ObjectLinks(),
        namespace: String = "shop",
    ) {
        objects.getOrPut(kind.type) { mutableListOf() } +=
            GenericObjectSummary("${namespace}_$name", name, namespace, null, links)
    }

    private fun owned(uid: String, vararg owners: String) =
        ObjectLinks(uid = uid, ownerUids = owners.toList())

    private fun uses(kind: ResourceKind<*, *>, name: String) =
        ObjectLinks(uses = setOf(ObjectReference(kind.type, name)))

    private fun edges(): Set<Pair<String, String>> = groupConnected(objects)
        .flatMap { it.edges }
        .map { it.from.short() to it.to.short() }
        .toSet()

    /** `apps/v1/deployments/shop/web` as `deployments/web`. */
    private fun String.short() = split('/').let { "${it[it.size - 3]}/${it.last()}" }

    @Test
    fun `an owner points to what it owns, whatever the kinds`() {
        val rollouts = ResourceKinds.generic(
            ResourceType("argoproj.io", "v1alpha1", "rollouts", "Rollout"),
        )
        given(rollouts, "web", owned("1"))
        given(ResourceKinds.ReplicaSets, "web-a", owned("2", "1"))
        given(ResourceKinds.Pods, "web-a-x", owned("3", "2"))

        assertEquals(
            setOf("rollouts/web" to "replicasets/web-a", "replicasets/web-a" to "pods/web-a-x"),
            edges(),
        )
    }

    @Test
    fun `a service points to the pods that carry every label it selects`() {
        given(
            ResourceKinds.Services,
            "web",
            ObjectLinks(selector = mapOf("app" to "web", "tier" to "ui")),
        )
        given(
            ResourceKinds.Pods,
            "match",
            ObjectLinks(labels = mapOf("app" to "web", "tier" to "ui", "x" to "y")),
        )
        given(ResourceKinds.Pods, "partial", ObjectLinks(labels = mapOf("app" to "web")))

        assertEquals(setOf("services/web" to "pods/match"), edges())
    }

    @Test
    fun `a service without a selector selects nothing`() {
        given(ResourceKinds.Services, "external")
        given(ResourceKinds.Pods, "web", ObjectLinks(labels = mapOf("app" to "web")))

        assertEquals(emptySet<Any>(), edges())
        assertEquals(2, groupConnected(objects).size)
    }

    @Test
    fun `an ingress points to its services`() {
        given(ResourceKinds.Ingresses, "web", ObjectLinks(backends = setOf("ui", "api")))
        given(ResourceKinds.Services, "ui")
        given(ResourceKinds.Services, "api")

        assertEquals(
            setOf("ingresses/web" to "services/ui", "ingresses/web" to "services/api"),
            edges(),
        )
    }

    @Test
    fun `configuration and storage point to the pod that uses them`() {
        val kinds = listOf(
            ResourceKinds.ConfigMaps,
            ResourceKinds.Secrets,
            ResourceKinds.PersistentVolumeClaims,
        )
        kinds.forEach { given(it, "data") }
        given(
            ResourceKinds.Pods,
            "db",
            ObjectLinks(uses = kinds.map { ObjectReference(it.type, "data") }.toSet()),
        )

        assertEquals(kinds.map { "${it.type.plural}/data" to "pods/db" }.toSet(), edges())
    }

    @Test
    fun `references to objects that are not listed are left out`() {
        given(ResourceKinds.Pods, "web", uses(ResourceKinds.Secrets, "hidden").copy(ownerUids = listOf("gone")))
        given(ResourceKinds.Ingresses, "web", ObjectLinks(backends = setOf("gone")))

        val groups = groupConnected(objects)

        assertEquals(2, groups.size)
        assertTrue(groups.all { it.nodes.size == 1 && it.edges.isEmpty() })
    }

    @Test
    fun `a name is only looked up in the namespace it was written in`() {
        given(ResourceKinds.Pods, "web", uses(ResourceKinds.ConfigMaps, "settings"))
        given(ResourceKinds.ConfigMaps, "settings", namespace = "other")

        assertEquals(emptySet<Any>(), edges())
    }

    @Test
    fun `the certificate every pod mounts does not join them`() {
        given(ResourceKinds.ConfigMaps, "kube-root-ca.crt")
        given(ResourceKinds.Pods, "a", uses(ResourceKinds.ConfigMaps, "kube-root-ca.crt"))
        given(ResourceKinds.Pods, "b", uses(ResourceKinds.ConfigMaps, "kube-root-ca.crt"))

        assertEquals(3, groupConnected(objects).size)
    }

    @Test
    fun `owners in a circle, or owning themselves, still form one group`() {
        given(ResourceKinds.Jobs, "a", owned("1", "2"))
        given(ResourceKinds.Jobs, "b", owned("2", "1"))
        given(ResourceKinds.Jobs, "self", owned("3", "3"))

        val groups = groupConnected(objects)

        assertEquals(listOf(2, 1), groups.map { it.nodes.size })
        assertEquals(setOf("jobs/a" to "jobs/b", "jobs/b" to "jobs/a"), edges())
    }

    @Test
    fun `groups are named after their main workload and the largest comes first`() {
        given(ResourceKinds.ConfigMaps, "alone")
        given(ResourceKinds.Services, "a-web", ObjectLinks(selector = mapOf("app" to "web")))
        given(ResourceKinds.Pods, "web-x", owned("3", "2").copy(labels = mapOf("app" to "web")))
        given(ResourceKinds.ReplicaSets, "web-a", owned("2", "1"))
        given(ResourceKinds.Deployments, "web", owned("1"))

        val groups = groupConnected(objects)

        assertEquals(listOf("web", "alone"), groups.map { it.main.summary.name })
        assertEquals(ResourceKinds.Deployments.type, groups.first().main.type)
        assertEquals(4, groups.first().nodes.size)
    }
}
