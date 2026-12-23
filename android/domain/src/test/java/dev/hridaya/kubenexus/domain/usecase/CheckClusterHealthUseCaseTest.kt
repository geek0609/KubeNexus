package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CheckClusterHealthUseCaseTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var fakeRepository: FakeClusterRepository
    private lateinit var useCase: CheckClusterHealthUseCase

    @Before
    fun setUp() {
        fakeRepository = FakeClusterRepository()
        useCase = CheckClusterHealthUseCase(fakeRepository)
    }

    @Test
    fun `checkHealth queries health by clusterId`() = runTest(testDispatcher) {
        val result = useCase.checkHealth("cluster-1")
        assertTrue(result is Result.Success)
        val health = (result as Result.Success).data
        assertTrue(health.livez)
        assertTrue(health.readyz)
        assertEquals("v1.30.0", health.serverVersion)
        assertEquals("Ready", health.statusMessage)
    }
}
