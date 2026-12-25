package studio.apps.chat

import studio.apps.chat.timeline.ArrivalKind
import studio.apps.chat.timeline.AutoScroll
import studio.apps.chat.timeline.NewRows
import studio.apps.chat.timeline.ScrollRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Explicit boundary distances in dp and sequence keys.
@Suppress("MagicNumber")
class AutoScrollTest {
    private val state = AutoScroll()

    @Test
    fun inclusiveThresholdAndChipTarget() {
        for (distance in listOf(0f, 35f, 120f)) {
            assertEquals(ScrollRequest.SpringToBottom, state.reveal(1, ArrivalKind.INCOMING, distance))
        }
        assertEquals(ScrollRequest.Stay, state.reveal(2, ArrivalKind.INCOMING, 120.1f))
        state.reveal(3, ArrivalKind.TYPING, 200f)
        state.reveal(3, ArrivalKind.INCOMING, 200f)
        assertEquals(NewRows(2, 2), state.chip)
        assertEquals(ScrollRequest.FirstNew(2), state.tapChip())
        assertEquals(NewRows(2, 2), state.chip)
        state.reachedBottom()
        assertNull(state.chip)
        assertEquals(ScrollRequest.SpringToBottom, state.tapChip())
    }

    @Test
    fun noMotionDuringTouchAndReleaseUsesLatestPosition() {
        state.touchDown()
        assertEquals(ScrollRequest.Stay, state.reveal(4, ArrivalKind.INCOMING, 0f))
        assertEquals(ScrollRequest.Stay, state.tapChip())
        assertEquals(ScrollRequest.Stay, state.release(500f))
        assertEquals(NewRows(4, 1), state.chip)
        state.touchDown()
        assertEquals(ScrollRequest.Stay, state.reveal(5, ArrivalKind.SENT, 500f))
        assertEquals(ScrollRequest.SpringToBottom, state.release(500f))
        assertEquals(NewRows(4, 1), state.chip)
        state.reachedBottom()
        assertNull(state.chip)
        assertEquals(ScrollRequest.SpringToBottom, state.reveal(6, ArrivalKind.SENT, 800f))
        assertEquals(ScrollRequest.SpringToBottom, state.reveal(7, ArrivalKind.TYPING, 25f))
        assertNull(state.chip)
    }
}
