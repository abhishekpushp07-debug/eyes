package studio.apps.evidence

import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import studio.apps.evidence.detail.PinDetail
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class PinDetailTest {
    private val source = PinSource("row", "Log", null, "day")
    private val pin = HeldPin("entry", "Time", "Evening", source, false)

    @Test
    fun preservePresentationOrderAndNeverRemoveStoryEvidence() {
        val history = mutableListOf("B", "A")
        val detail = PinDetail(pin, "evening", history, null)
        history.clear()
        assertEquals(listOf("B", "A"), detail.shownTo)
        detail.showSource { assertEquals(source, it) }
        assertFalse(detail.removable)
        detail.remove { error("story pin") }
        assertNull(detail.modelKey)
    }

    @Test
    fun removalUsesTheSavedPinHandle() {
        val detail = PinDetail(pin.copy(player = true), "morning", emptyList(), "sample")
        val removed = mutableListOf<String>()
        assertTrue(detail.removable)
        detail.remove(removed::add)
        assertEquals(listOf("entry"), removed)
        assertEquals("sample", detail.modelKey)
    }
}
