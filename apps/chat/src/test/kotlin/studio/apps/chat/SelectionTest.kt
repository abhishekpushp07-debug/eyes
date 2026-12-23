package studio.apps.chat

import studio.apps.chat.timeline.Selection
import studio.apps.chat.timeline.SelectionAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Two visible sequences and a later arrival exercise replacement and dismissal.
@Suppress("MagicNumber")
class SelectionTest {
    @Test
    fun longPressOffersOnlyAllowedActionsAndBackConsumesOnce() {
        var ticks = 0
        val selection = Selection({ ticks++ })
        assertTrue(selection.actions(true).isEmpty())
        selection.longPress(10)
        selection.longPress(10)
        assertEquals(1, ticks)
        assertEquals(SelectionAction.entries, selection.actions(true))
        assertEquals(listOf(SelectionAction.SAVE_EVIDENCE, SelectionAction.INFO), selection.actions(false))
        selection.windowChanged { it in 5L..11L }
        assertEquals(10L, selection.key)
        assertTrue(selection.clear())
        assertFalse(selection.clear())
        assertNull(selection.key)
    }

    @Test
    fun changingSelectionAndScrollingFarPublishOnlyTheActiveKey() {
        val changes = mutableListOf<Long?>()
        val selection = Selection({}, changes::add)
        selection.longPress(10)
        selection.longPress(12)
        selection.windowChanged { it in 30L..50L }
        assertEquals(listOf(10L, 12L, null), changes)
    }
}
