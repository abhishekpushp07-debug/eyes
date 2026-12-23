package studio.ui.phone

import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.EndingTiming
import studio.ui.phone.lock.EpisodeEnding
import studio.ui.phone.notify.Arrival
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class EpisodeEndingTest {
    private val line = Arrival(7L, "last", "A", "Final")
    private val initial = EpisodeEnding(line, EndingTiming(500L, 350L, 200L))

    @Test
    fun blackAndHoldCannotBeSkipped() {
        assertEquals(initial, initial.advance(499L).state)
        val sleep = initial.advance(500L)
        assertTrue(sleep.playSleep)
        assertEquals(EndingStage.SLEEP, sleep.state.stage)
        val black = sleep.state.advance(850L)
        assertEquals(EndingStage.BLACK, black.state.stage)
        assertNull(black.state.row)
        assertEquals(black.state, black.state.advance(1_849L).state)
        assertFalse(black.state.continueTap().completeAndReturnToTitle)
        val wake = black.state.advance(1_850L)
        val held = wake.state.advance(2_050L)
        assertTrue(held.playArrival)
        assertEquals(line, held.state.row)
        assertEquals(held.state, held.state.continueTap().state)
        assertEquals(held.state, held.state.advance(4_549L).state)
        val ready = held.state.advance(4_550L)
        assertEquals(EndingStage.CONTINUE, ready.state.stage)
        assertFalse(ready.playArrival)
        val result = ready.state.continueTap()
        assertTrue(result.completeAndReturnToTitle)
        assertFalse(result.state.continueTap().completeAndReturnToTitle)
    }

    @Test
    fun firstRenderedFrameOwnsTheDeadline() {
        val wake = initial.copy(stage = EndingStage.WAKE, enteredMs = 1_850L)
        val late = wake.advance(10_000L).state
        assertEquals(12_500L, late.deadlineMs())
        assertEquals(EndingStage.HELD, late.advance(12_499L).state.stage)
    }
}
