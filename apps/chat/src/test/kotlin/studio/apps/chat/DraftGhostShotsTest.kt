package studio.apps.chat

import studio.apps.chat.composer.DraftGhost
import studio.apps.chat.composer.DraftPhase
import studio.apps.chat.composer.SendActions
import studio.apps.chat.composer.SendFlow
import studio.apps.chat.composer.conversationTap
import studio.apps.chat.composer.field
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

// Six graphemes at 90 ms each, 180 ms hold, 30 ms per backward step.
@Suppress("MagicNumber")
class DraftGhostShotsTest {
    @Test
    fun everyTapIsInertAndDeletionPreservesClusters() {
        val text = "ab👩🏽‍💻def"
        val draft = DraftGhost(text, 90, 180) { "Typed and deleted $it" }
        val actions =
            SendActions(
                { error("hurry") },
                { error("confirm") },
                { error("cue") },
                { error("scroll") },
                { error("send") },
            )
        val flow = SendFlow(draft.sample(0).composer, actions) { }
        for (time in 0L..900L step 10) {
            val frame = draft.sample(time)
            assertFalse(frame.composer.field(sampleWords).enabled)
            flow.update(frame.composer)
            flow.tap(time)
            conversationTap(frame.composer, false) { error("hurried") }
            assertEquals(frame, draft.sample(time))
        }
        assertEquals("ab", draft.sample(180).composer.visible)
        assertEquals('b', draft.sample(180).lit)
        assertEquals(text, draft.sample(540).composer.visible)
        assertEquals(DraftPhase.REST, draft.sample(719).phase)
        assertEquals("ab👩🏽‍💻", draft.sample(810).composer.visible)
        assertEquals("a", draft.sample(899).composer.visible)
        assertEquals(DraftPhase.EMPTY, draft.sample(900).phase)
        assertEquals("", draft.sample(900).composer.visible)
        assertNull(draft.announcement(539))
        assertEquals("Typed and deleted $text", draft.announcement(540))
        assertNull(draft.announcement(900))
    }
}
