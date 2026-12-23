package dev.hridaya.kubenexus.presentation.common.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ReplicaStepperTest {

    @Test
    fun `steps stay within the range`() {
        assertEquals("4", steppedReplicas("3", 1, 1..500))
        assertEquals("1", steppedReplicas("1", -1, 1..500))
        assertEquals("500", steppedReplicas("500", 1, 1..500))
        assertEquals("500", steppedReplicas("9999", -1, 1..500))
    }

    @Test
    fun `an emptied field starts at the lowest count`() {
        assertEquals("1", steppedReplicas("", 1, 1..500))
    }
}
