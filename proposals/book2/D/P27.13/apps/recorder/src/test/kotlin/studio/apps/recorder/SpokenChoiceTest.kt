package studio.apps.recorder

import kotlin.test.*
import studio.apps.recorder.live.LiveRecording
import studio.apps.recorder.live.SpokenChoice
import studio.apps.recorder.live.SpokenChoice.Option
import studio.apps.recorder.live.StopControl.Hand
import studio.engine.session.RecorderState
import studio.kernel.ThreadId

class SpokenChoiceTest {
    private val thread = ThreadId("take")
    private val state = RecorderState.Live(thread, "Room", 0L, null)
    private var frame: LiveRecording.Frame? = null
    private val live = LiveRecording(thread, { frame }) { error("stop") }
    private fun show(hand: Hand = Hand.INERT) = live.Frame(state, emptyList(), hand, 0).also { frame = it }
    private val options = mutableListOf(Option("a", "same"), Option("b", "same"))
    private var current: SpokenChoice? = null
    private val picks = mutableListOf<String>()
    private fun offer() = SpokenChoice(live, options, { current }) { _, option ->
        picks += option.id
    }.also { current = it }

    @Test fun rowsUseBoundIdentityEvenWhenWordsMatch() {
        val page = show()
        val prompt = offer()
        options.clear()
        assertEquals(listOf("same", "same"), prompt.rows(page))
        assertFalse(prompt.select(page, -1))
        assertTrue(prompt.select(page, 1))
        assertTrue(prompt.rows(page).isEmpty())
        assertFalse(prompt.select(page, 0))
        assertEquals(listOf("b"), picks)
    }

    @Test fun equalRetryAndRestoredPageCannotBorrowAuthority() {
        val old = show()
        val first = offer()
        val next = offer()
        assertFalse(first.select(old, 1))
        assertFalse(next.select(show(Hand.AWAITING_RECORDER_STOP), 1))
        val fresh = show()
        assertFalse(next.select(old, 0))
        current = null
        assertFalse(next.select(fresh, 1))
        assertTrue(picks.isEmpty())
    }

    @Test fun missingAcknowledgementCannotRepeatAChoice() {
        val prompt = SpokenChoice(live, options, { current }) { page, option ->
            picks += option.id
            assertFalse(assertNotNull(current).select(page, 0))
            error("lost reply")
        }
        current = prompt
        assertFailsWith<IllegalStateException> { prompt.select(show(), 1) }
        assertFalse(prompt.select(show(), 0))
        assertEquals(listOf("b"), picks)
    }

    @Test fun duplicateBindingsAreRejected() {
        options.add(options.first())
        assertFailsWith<IllegalArgumentException> { offer() }
        assertNull(current)
    }
}
