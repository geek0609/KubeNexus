package dev.hridaya.kubenexus.presentation.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LaunchRequestTest {

    @Test
    fun `a cluster shortcut needs a cluster`() {
        assertEquals(LaunchRequest.Cluster("c1"), parseLaunchRequest(ACTION_OPEN_CLUSTER, "c1"))
        assertNull(parseLaunchRequest(ACTION_OPEN_CLUSTER, null))
    }
}
