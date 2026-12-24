package studio.ui.phone

import studio.ui.phone.shell.BubbleSwipe
import studio.ui.phone.shell.Edge
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.exclusionBands
import studio.ui.phone.shell.homeGesture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Pixel coordinates exercise clipping at the window and platform boundaries.
@Suppress("MagicNumber")
internal class GestureAreaTest {
    @Test
    fun independentEdgeBudgetsAndInvalidRows() {
        val rows =
            listOf(
                BubbleSwipe(Edge.Start, -32, 130),
                BubbleSwipe(Edge.End, 900, 500),
                BubbleSwipe(Edge.Start, 140, 500),
                BubbleSwipe(Edge.End, 90, 800),
                BubbleSwipe(Edge.Start, 510, 600),
            )
        val bands = exclusionBands(rows, density = 1.5f, height = 640)
        Edge.entries.forEach { edge ->
            assertEquals(300, bands.filter { it.edge == edge }.sumOf { it.bottom - it.top })
        }
        assertEquals(listOf(0, 140, 90), bands.map { it.top })
        assertEquals(emptyList(), exclusionBands(rows, Float.NaN, 600))
    }

    @Test
    fun swipeOnlyGoesHomeIfUpward() {
        assertEquals(PhoneAction.Home, homeGesture(5f, -48f, 8f))
        assertNull(homeGesture(30f, -20f, 8f))
        assertNull(homeGesture(0f, -4f, 8f))
        assertNull(homeGesture(0f, 40f, 8f))
    }
}
