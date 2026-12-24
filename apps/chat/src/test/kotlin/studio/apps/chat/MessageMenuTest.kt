package studio.apps.chat

import studio.apps.chat.gesture.MessageActions
import studio.apps.chat.gesture.MessageMenu
import studio.apps.chat.gesture.MessageTarget
import studio.apps.chat.timeline.Selection
import studio.apps.chat.timeline.SelectionAction
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Selection moves from sequence seven to eight between menu draws.
@Suppress("MagicNumber")
class MessageMenuTest {
    @Test
    fun savingUsesTheSelectedTargetAndSubmissionRechecksTheLiveTool() {
        val id = ThreadId("demo")
        val selection = Selection({})
        val saves = mutableListOf<MessageTarget>()
        val submissions = mutableListOf<MessageTarget>()
        var waiting = false
        var cues = 0
        val words = Lexicon(mapOf("chat.menu.save" to "Keep as {evidence}", "evidence.title" to "item"))
        val actions = MessageActions(saves::add, { cues++ }, submissions::add, {}, { waiting })
        val menu = MessageMenu(id, selection, words, actions)
        selection.longPress(7)
        assertEquals("Keep as item", menu.label(SelectionAction.SAVE_EVIDENCE))
        assertTrue(menu.choose(7, SelectionAction.SAVE_EVIDENCE))
        assertEquals(listOf(MessageTarget(id, 7)), saves)
        assertEquals(1, cues)
        assertFalse(menu.choose(7, SelectionAction.SAVE_EVIDENCE))
        selection.longPress(8)
        assertFalse(SelectionAction.USE_AS_ANSWER in menu.offered())
        waiting = true
        assertTrue(SelectionAction.USE_AS_ANSWER in menu.offered())
        assertFalse(menu.choose(7, SelectionAction.USE_AS_ANSWER))
        waiting = false
        assertFalse(menu.choose(8, SelectionAction.USE_AS_ANSWER))
        waiting = true
        assertTrue(menu.choose(8, SelectionAction.USE_AS_ANSWER))
        assertEquals(listOf(MessageTarget(id, 8)), submissions)
    }
}
