package dev.hridaya.kubenexus.domain.headlamp

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ServiceDetails
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.domain.resources.ServiceSummary
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FindHeadlampServicesUseCaseTest {

    private val repository = FakeResourceRepository()
    private val useCase = FindHeadlampServicesUseCase(repository)

    private fun port(port: Int, name: String?) = ServicePortDetail(
        port = port,
        targetPort = 4466,
        nodePort = null,
        protocol = "TCP",
        name = name,
    )

    private fun givenChartServices(vararg services: Pair<String, List<ServicePortDetail>>) {
        repository.givenList(
            ResourceKinds.Services,
            Result.Success(
                services.map { (name, ports) ->
                    ServiceSummary(name, name, "tools", "ClusterIP", "10.96.0.1", ports, 1000L)
                },
            ),
        )
    }

    private fun givenManifestService(selector: Map<String, String>) {
        repository.givenDescribe(
            ResourceKinds.Services,
            Result.Success(
                ServiceDetails(
                    name = "headlamp",
                    namespace = "kube-system",
                    creationTimestampMillis = 1000L,
                    type = "ClusterIP",
                    clusterIP = "10.96.0.2",
                    clusterIPs = listOf("10.96.0.2"),
                    externalIPs = emptyList(),
                    selector = selector,
                    ports = listOf(port(80, name = null)),
                    labels = emptyMap(),
                    annotations = emptyMap(),
                ),
            ),
        )
    }

    @Test
    fun `finds every chart install by its label, on the http port`() = runTest {
        givenChartServices(
            "headlamp" to listOf(port(9090, "metrics"), port(8080, "http")),
            "team-headlamp" to listOf(port(80, "http")),
        )

        assertEquals(
            listOf(
                HeadlampService("c1", "tools", "headlamp", 8080),
                HeadlampService("c1", "tools", "team-headlamp", 80),
            ),
            useCase("c1"),
        )
        assertEquals(
            FakeResourceRepository.ListCall(
                "c1",
                ResourceKinds.Services,
                NamespaceScope.All,
                mapOf("app.kubernetes.io/name" to "headlamp"),
            ),
            repository.listCalls.single(),
        )
    }

    @Test
    fun `finds the plain manifest's unlabelled service, even when listing is forbidden`() =
        runTest {
            repository.givenList(
                ResourceKinds.Services,
                Result.Error(AppError.Unknown("services is forbidden")),
            )
            givenManifestService(selector = mapOf("k8s-app" to "headlamp"))

            assertEquals(
                listOf(HeadlampService("c1", "kube-system", "headlamp", 80)),
                useCase("c1"),
            )
        }

    @Test
    fun `an unrelated service with the manifest's name is not Headlamp`() = runTest {
        givenManifestService(selector = mapOf("app" to "other"))

        assertEquals(emptyList<HeadlampService>(), useCase("c1"))
    }

    @Test
    fun `finds nothing when there is no Headlamp or it cannot be looked up`() = runTest {
        assertEquals(emptyList<HeadlampService>(), useCase("c1"))

        repository.givenList(
            ResourceKinds.Services,
            Result.Error(AppError.Unknown("services is forbidden")),
        )
        assertEquals(emptyList<HeadlampService>(), useCase("c1"))
    }
}
