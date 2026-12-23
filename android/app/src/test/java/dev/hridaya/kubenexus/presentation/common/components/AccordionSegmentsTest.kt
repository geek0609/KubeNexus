package dev.hridaya.kubenexus.presentation.common.components

import org.junit.Assert.assertEquals
import org.junit.Test

class AccordionSegmentsTest {

    @Test
    fun `collapsed runs join and an open group stands alone`() {
        val segments = accordionSegments(
            groups = listOf("a" to 2, "b" to 3, "c" to 4, "d" to 1, "e" to 5),
            isOpen = { it == "c" },
        )

        assertEquals(AccordionSegment(0, 2), segments["a"])
        assertEquals(AccordionSegment(1, 2), segments["b"])
        assertEquals(AccordionSegment(0, 5), segments["c"])
        assertEquals(AccordionSegment(0, 2), segments["d"])
        assertEquals(AccordionSegment(1, 2), segments["e"])
    }

    @Test
    fun `adjacent open groups are separate blocks`() {
        val segments = accordionSegments(
            groups = listOf("a" to 2, "b" to 1),
            isOpen = { true },
        )

        assertEquals(AccordionSegment(0, 3), segments["a"])
        assertEquals(AccordionSegment(0, 2), segments["b"])
    }
}
