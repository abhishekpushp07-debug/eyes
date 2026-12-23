package studio.apps.chat

import studio.apps.chat.composer.AutoSend
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.conversationTap
import studio.apps.chat.composer.pacedDuration
import kotlin.test.Test
import kotlin.test.assertEquals

// Explicit active-clock deadlines, including same-frame manual send and cancellation.
@Suppress("MagicNumber")
class AutoSendTest {
    @Test
    fun manualAndAutomaticDeliveryConsumeExactlyOneSchedule() {
        var sends = 0
        val timer = AutoSend { sends++ }
        timer.ready(20, 500, true)
        timer.advance(519)
        assertEquals(0, sends)
        assertEquals(0.5f, timer.progress(270))
        timer.advance(520)
        timer.sendEarly()
        assertEquals(1, sends)
        timer.ready(700, 500, true)
        timer.sendEarly()
        timer.advance(1200)
        assertEquals(2, sends)
        timer.ready(1300, 0, false)
        timer.advance(2000)
        assertEquals(2, sends)
    }

    @Test
    fun hurrySkipsControlsAndDraftsAndOnlyTheDirectorChangesText() {
        var state: ComposerState = ComposerState.Composing("Sample", 1)
        var presses = 0
        val hurry = {
            presses++
            state = ComposerState.Ready("Sample")
        }
        conversationTap(state, true, hurry)
        conversationTap(ComposerState.Ghost("x", null), false, hurry)
        assertEquals(0, presses)
        conversationTap(state, false, hurry)
        assertEquals(1, presses)
        assertEquals(ComposerState.Ready("Sample"), state)
        assertEquals(110L, pacedDuration(220, 2f))
        assertEquals(220L, pacedDuration(220, Float.NaN))
    }
}
