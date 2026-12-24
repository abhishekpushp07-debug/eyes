package studio.apps.chat

import studio.apps.chat.composer.GuardedControls
import studio.apps.chat.composer.InputGuard
import studio.apps.chat.gesture.MessageActions
import studio.apps.chat.gesture.MessageMenu
import studio.apps.chat.gesture.MessageTarget
import studio.apps.chat.timeline.Selection
import studio.apps.chat.timeline.SelectionAction
import studio.kernel.ThreadId
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// A stale row can still have the same action set as the newly selected row.
@Suppress("MagicNumber")
class GuardedMessageTest {
    private val thread = ThreadId("current")
    private val selection = Selection({})
    private val saved = mutableListOf<MessageTarget>()
    private val shown = mutableListOf<MessageTarget>()
    private val actions = MessageActions(saved::add, {}, { error("Unexpected submit") }, shown::add, { false })
    private val menu = MessageMenu(thread, selection, Lexicons.defaults, actions)
    private var version = 10L
    private val guard = InputGuard { version }

    @Test
    fun oldTargetCannotConsumeTheCurrentInputLock() {
        selection.longPress(7)
        val token = guard.drawn()
        val controls = GuardedControls(guard, token)
        selection.longPress(8)
        assertFalse(controls.message(menu, 7, SelectionAction.SAVE_EVIDENCE, 10))
        assertTrue(guard.enabled(token, 10))
        assertEquals(8L, selection.key)
        assertTrue(controls.message(menu, 8, SelectionAction.SAVE_EVIDENCE, 11))
        assertFalse(guard.enabled(token, 11))
        assertEquals(listOf(MessageTarget(thread, 8)), saved)
    }

    @Test
    fun infoRequiresACurrentTokenButDoesNotLockTheNextStoryInput() {
        selection.longPress(8)
        val old = GuardedControls(guard, guard.drawn())
        version++
        assertFalse(old.message(menu, 8, SelectionAction.INFO, 0))
        val resized = GuardedControls(guard, guard.drawn())
        guard.invalidateControls()
        assertFalse(resized.message(menu, 8, SelectionAction.INFO, 1))
        assertTrue(shown.isEmpty())
        assertEquals(8L, selection.key)
        val current = guard.drawn()
        assertTrue(GuardedControls(guard, current).message(menu, 8, SelectionAction.INFO, 2))
        assertEquals(listOf(MessageTarget(thread, 8)), shown)
        assertTrue(guard.enabled(current, 2))
    }
}
