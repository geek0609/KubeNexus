package dev.hridaya.kubenexus.domain.model.resource

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PodOwnersTest {
    @Test
    fun `custom groups under k8s io own pods and built-in groups do not`() {
        assertNotNull(ResourceType("jobset.x-k8s.io", "v1", "jobsets", "JobSet").podIntermediates)
        assertNull(ResourceType("networking.k8s.io", "v1", "ingresses", "Ingress").podIntermediates)
    }
}
