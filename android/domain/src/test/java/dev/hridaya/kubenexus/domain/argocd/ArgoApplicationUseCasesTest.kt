package dev.hridaya.kubenexus.domain.argocd

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.resources.ArgoDestination
import dev.hridaya.kubenexus.domain.resources.ArgoSyncPolicy
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArgoApplicationUseCasesTest {

    private val resources = FakeResourceRepository()
    private val refresh = RefreshArgoApplicationUseCase(resources)
    private val sync = SyncArgoApplicationUseCase(resources)

    private val conflict = Result.Error(AppError.Conflict("the object has been modified"))

    private val guestbook = ArgoApplicationDetails(
        manifest = GenericObjectDetails(
            name = "guestbook",
            namespace = "argocd",
            creationTimestampMillis = null,
            labels = emptyMap(),
            annotations = emptyMap(),
            type = null,
            entries = emptyList(),
            sensitive = false,
        ),
        healthStatus = null,
        healthMessage = null,
        syncStatus = null,
        project = null,
        sources = emptyList(),
        destination = ArgoDestination(server = null, clusterName = null, namespace = null),
        lastOperation = null,
        operationInProgress = false,
        isDeleting = false,
        resourceVersion = "7",
        syncPolicy = ArgoSyncPolicy(),
    )

    private fun givenApplication(application: ArgoApplicationDetails) =
        resources.givenDescribe(ResourceKinds.ArgoApplications, Result.Success(application))

    /** Refuses the first patches, as each of [versions] had already replaced the one that was read. */
    private fun givenChangesMeanwhile(vararg versions: ArgoApplicationDetails) {
        val remaining = versions.iterator()
        resources.onPatch = {
            if (remaining.hasNext()) {
                givenApplication(remaining.next())
                conflict
            } else {
                Result.Success(Unit)
            }
        }
    }

    private suspend fun syncGuestbook() = sync("c1", "argocd", "guestbook")

    @Test
    fun `refresh annotates the application`() = runTest {
        assertTrue(refresh("c1", "argocd", "guestbook").isSuccess)

        assertEquals(
            FakeResourceRepository.PatchCall(
                "c1",
                ResourceKinds.ArgoApplications,
                "argocd",
                "guestbook",
                """{"metadata":{"annotations":{"argocd.argoproj.io/refresh":"normal"}}}""",
            ),
            resources.patchCalls.single(),
        )
    }

    @Test
    fun `sync sets the operation and clears the state of the last one`() = runTest {
        givenApplication(guestbook)

        assertTrue(syncGuestbook().isSuccess)

        assertEquals(
            """{"metadata":{"resourceVersion":"7"},""" +
                    """"operation":{"initiatedBy":{"username":"KubeNexus"},""" +
                    """"sync":{"syncStrategy":{"hook":{}}}},""" +
                    """"status":{"operationState":null}}""",
            resources.patchCalls.single().mergePatch,
        )
    }

    @Test
    fun `sync follows the application's options and retry but never prunes`() = runTest {
        givenApplication(
            guestbook.copy(
                syncPolicy = ArgoSyncPolicy(
                    syncOptions = listOf("CreateNamespace=true", "ServerSideApply=true"),
                    retry = """{"limit":5}""",
                ),
            ),
        )

        syncGuestbook()

        val patch = resources.patchCalls.single().mergePatch
        assertTrue(
            """"syncOptions":["CreateNamespace=true","ServerSideApply=true"]}""" in patch,
        )
        assertTrue(""""retry":{"limit":5}}""" in patch)
        assertFalse("prune" in patch)
    }

    @Test
    fun `sync leaves a running operation alone`() = runTest {
        givenApplication(guestbook.copy(operationInProgress = true))

        val result = syncGuestbook()

        assertEquals(
            "Another operation is already in progress",
            result.exceptionOrNull()?.message
        )
        assertTrue(resources.patchCalls.isEmpty())
    }

    @Test
    fun `sync does not touch an application that is being deleted`() = runTest {
        givenApplication(guestbook.copy(isDeleting = true))

        assertTrue(syncGuestbook().isError)
        assertTrue(resources.patchCalls.isEmpty())
    }

    @Test
    fun `sync is tried again when the application changed after it was read`() = runTest {
        givenApplication(guestbook)
        givenChangesMeanwhile(guestbook.copy(resourceVersion = "8"))

        assertTrue(syncGuestbook().isSuccess)
        assertEquals(2, resources.patchCalls.size)
        assertTrue("\"resourceVersion\":\"8\"" in resources.patchCalls.last().mergePatch)
    }

    @Test
    fun `sync notices an operation that started after the application was read`() = runTest {
        givenApplication(guestbook)
        givenChangesMeanwhile(guestbook.copy(resourceVersion = "8", operationInProgress = true))

        assertEquals(
            "Another operation is already in progress",
            syncGuestbook().exceptionOrNull()?.message,
        )
        assertEquals(1, resources.patchCalls.size)
    }

    @Test
    fun `sync refused for another reason is not repeated`() = runTest {
        givenApplication(guestbook)
        resources.patchResult = Result.Error(AppError.Forbidden("forbidden"))

        assertEquals("forbidden", syncGuestbook().exceptionOrNull()?.message)
        assertEquals(1, resources.patchCalls.size)
    }

    @Test
    fun `sync gives up on an application that keeps changing`() = runTest {
        givenApplication(guestbook)
        resources.patchResult = conflict

        assertEquals(conflict, syncGuestbook())
        assertEquals(3, resources.patchCalls.size)
    }
}
