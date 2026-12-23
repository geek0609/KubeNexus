package dev.hridaya.kubenexus.presentation.resources

import dev.hridaya.kubenexus.domain.explore.APIResource
import dev.hridaya.kubenexus.ui.icons.AppIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomResourcesTest {

    private val verbs = listOf("get", "list", "watch")

    private fun api(
        name: String,
        kind: String,
        groupVersion: String,
        namespaced: Boolean = true,
        verbs: List<String> = this.verbs,
        group: String = "",
        version: String = "",
    ) = APIResource(
        name = name,
        kind = kind,
        groupVersion = groupVersion,
        namespaced = namespaced,
        verbs = verbs,
        group = group,
        version = version,
    )

    @Test
    fun `built-in kinds and subresources are not custom resources`() {
        val presentations = customResourcePresentations(
            listOf(
                api("pods", "Pod", "v1"),
                api("deployments", "Deployment", "apps/v1", group = "apps", version = "v1"),
                api("ingresses", "Ingress", "networking.k8s.io/v1"),
                api("widgets/status", "Widget", "example.com/v1"),
            ),
        )

        assertTrue(presentations.isEmpty())
    }

    @Test
    fun `a resource from another group becomes a custom resource, even without a stored group and version`() {
        val presentation = customResourcePresentations(
            listOf(api("widgets", "Widget", "example.com/v1alpha1", namespaced = true)),
        ).single()

        val type = presentation.kind.type
        assertEquals("example.com", type.group)
        assertEquals("v1alpha1", type.version)
        assertEquals("example.com/v1alpha1/widgets", type.key)
        assertEquals("Widget", type.kind)
        assertEquals("Widget", presentation.title)
        assertEquals("widgets", presentation.description)
        assertFalse(presentation.creatable)
    }

    @Test
    fun `cluster-scoped custom resources stay cluster-scoped`() {
        val type = customResourcePresentations(
            listOf(
                api(
                    "clusterissuers",
                    "ClusterIssuer",
                    "cert-manager.io/v1",
                    namespaced = false
                )
            ),
        ).single().kind.type

        assertFalse(type.namespaced)
    }

    @Test
    fun `resources that cannot be listed are left out, and the rest are sorted by kind`() {
        val presentations = customResourcePresentations(
            listOf(
                api("zebras", "Zebra", "example.com/v1"),
                api("write-onlys", "WriteOnly", "example.com/v1", verbs = listOf("create")),
                api("apples", "Apple", "example.com/v1"),
            ),
        )

        assertEquals(listOf("Apple", "Zebra"), presentations.map { it.kind.type.kind })
    }

    @Test
    fun `gateway api kinds join Networking with their own icons`() {
        val discovered = customResourcePresentations(
            listOf(
                api("httproutes", "HTTPRoute", "gateway.networking.k8s.io/v1"),
                api("gateways", "Gateway", "gateway.networking.k8s.io/v1"),
                api("widgets", "Widget", "example.com/v1"),
            ),
        )

        val networking = ResourceCatalog.groupsWith(discovered).single { it.title == "Networking" }

        assertEquals(
            listOf("Gateway", "HTTPRoute"),
            networking.resources.takeLast(2).map { it.kind.type.kind },
        )
        assertTrue(discovered.filter { it.kind.type.knownApi != null }
            .none { it.icon == AppIcons.Outlined.Extension })
    }

    @Test
    fun `an unfamiliar gateway api kind is still listed under Networking, after the others`() {
        val discovered = customResourcePresentations(
            listOf(
                api("foos", "Foo", "gateway.networking.k8s.io/v1"),
                api("httproutes", "HTTPRoute", "gateway.networking.k8s.io/v1"),
            ),
        )

        val networking = ResourceCatalog.groupsWith(discovered).single { it.title == "Networking" }

        assertEquals(
            listOf("HTTPRoute", "Foo"),
            networking.resources.takeLast(2).map { it.kind.type.kind },
        )
    }

    private val argo = listOf(
        api("appprojects", "AppProject", "argoproj.io/v1alpha1"),
        api("applications", "Application", "argoproj.io/v1alpha1"),
        api("applicationsets", "ApplicationSet", "argoproj.io/v1alpha1"),
        api("rollouts", "Rollout", "argoproj.io/v1alpha1"),
        api("workflows", "Workflow", "argoproj.io/v1alpha1"),
    )

    @Test
    fun `argo cd kinds get a group of their own, without the other argo projects`() {
        val discovered = customResourcePresentations(argo)

        val group = ResourceCatalog.groupsWith(discovered).last()

        assertEquals("Argo CD", group.title)
        assertEquals(
            listOf("Applications", "ApplicationSets", "AppProjects"),
            group.resources.map { it.title },
        )
        assertEquals(
            listOf("Rollout", "Workflow"),
            discovered.filter { it.kind.type.knownApi == null }.map { it.kind.type.kind },
        )
    }

    @Test
    fun `a cluster without argo cd has no group for it`() {
        val discovered = customResourcePresentations(argo.takeLast(2))

        assertEquals(ResourceCatalog.groups, ResourceCatalog.groupsWith(discovered))
    }

    @Test
    fun `no kind is listed twice`() {
        val keys = ResourceCatalog.allWith(customResourcePresentations(argo)).map { it.key }

        assertEquals(keys.distinct(), keys)
    }
}
