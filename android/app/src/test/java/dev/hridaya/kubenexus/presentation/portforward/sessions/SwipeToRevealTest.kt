package dev.hridaya.kubenexus.presentation.portforward.sessions

import org.junit.Assert.assertEquals
import org.junit.Test

class SwipeToRevealTest {

    @Test
    fun `a flick past open does not carry a row on to the primary action`() {
        assertEquals(0f, settleVelocity(120f, 100f, 900f, RevealValue.Closed))
        assertEquals(0f, settleVelocity(-120f, 100f, -900f, RevealValue.Closed))
    }

    @Test
    fun `nor does a flick that closes one side and overshoots on the other`() {
        assertEquals(0f, settleVelocity(120f, 100f, 900f, RevealValue.EndOpen))
        assertEquals(0f, settleVelocity(-120f, 100f, -900f, RevealValue.StartOpen))
    }

    @Test
    fun `other flicks keep their velocity`() {
        assertEquals(900f, settleVelocity(50f, 100f, 900f, RevealValue.Closed))
        assertEquals(-900f, settleVelocity(120f, 100f, -900f, RevealValue.Closed))
        assertEquals(900f, settleVelocity(120f, 100f, 900f, RevealValue.StartOpen))
        assertEquals(-900f, settleVelocity(-120f, 100f, -900f, RevealValue.EndOpen))
    }

    private fun assertEquals(expected: Float, actual: Float) = assertEquals(expected, actual, 0f)
}
