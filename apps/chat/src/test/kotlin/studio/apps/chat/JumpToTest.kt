package studio.apps.chat

import studio.apps.chat.timeline.JumpGeometry
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.jumpTo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Viewport boundary, centre offset and two 450 ms pulses.
@Suppress("MagicNumber")
class JumpToTest {
    private val screen = Timeline((1L..100L).toList(), { it }, { RowKind.BUBBLE })

    @Test
    fun nearAndFarTargetsUseTheSameCentreAndOnlyTheTargetFlashes() {
        val near = checkNotNull(screen.jumpTo(25, { JumpGeometry(-1800, 80, 600) }, {}))
        val far = checkNotNull(screen.jumpTo(25, { JumpGeometry(1801, 80, 600) }, {}))
        assertTrue(near.animateScroll)
        assertFalse(far.animateScroll)
        assertEquals(75, near.index)
        assertEquals(-260, near.scrollOffset)
        assertEquals(near.scrollOffset, far.scrollOffset)
        val times = listOf(0L, 225L, 450L, 675L, 900L)
        assertEquals(listOf(0f, 0.32f, 0f, 0.32f, 0f), times.map { near.tint(25L, it) })
        assertTrue(times.all { near.tint(26L, it) == 0f })
    }

    @Test
    fun missingAndDerivedRowsNeverRequestGeometry() {
        var ignored = 0
        val synthetic = Timeline(listOf(-1L), { it }, { RowKind.UNREAD })
        assertNull(screen.jumpTo(101, { error("Hidden row") }, { ignored++ }))
        assertNull(synthetic.jumpTo(-1, { error("Derived row") }, { ignored++ }))
        assertEquals(2, ignored)
    }
}
