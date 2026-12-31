package com.infinicada.focuspocus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSizeTest {

    @Test
    fun `common widget sizes get the design made for them`() {
        assertEquals(WidgetSize.MEDIUM, WidgetSize.best(276, 220)) // 4x2 on a five-column grid
        assertEquals(WidgetSize.LARGE, WidgetSize.best(345, 190)) // 4x2 on a four-column grid
        assertEquals(WidgetSize.SMALL, WidgetSize.best(130, 220)) // 2x2
        assertEquals(WidgetSize.SQUARE, WidgetSize.best(170, 190))
        assertEquals(WidgetSize.LOW, WidgetSize.best(276, 102)) // 4x1
        assertEquals(WidgetSize.LOW_WIDE, WidgetSize.best(553, 117)) // 4x2 in landscape
    }

    @Test
    fun `without a measured size it is drawn as it is placed`() {
        assertEquals(WidgetSize.MEDIUM, WidgetSize.best(0, 0))
    }

    @Test
    fun `less room than any design needs leaves the ring`() {
        assertEquals(WidgetSize.TINY, WidgetSize.best(90, 60))
    }

    @Test
    fun `a larger font gets a simpler design once the text no longer fits`() {
        assertEquals(WidgetSize.LARGE, WidgetSize.best(345, 190, fontScale = 1.3f))
        assertEquals(WidgetSize.LOW, WidgetSize.best(345, 190, fontScale = 1.5f))
        assertEquals(WidgetSize.SQUARE, WidgetSize.best(276, 220, fontScale = 2f))
    }

    @Test
    fun `a smaller font never asks for less room than the rings take`() {
        WidgetSize.entries.forEach { size ->
            assertEquals(size.widthAt(1f), size.widthAt(0.85f), 0f)
            assertEquals(size.heightAt(1f), size.heightAt(0.85f), 0f)
            assertTrue(size.ring < size.heightAt(0.85f))
        }
    }
}
