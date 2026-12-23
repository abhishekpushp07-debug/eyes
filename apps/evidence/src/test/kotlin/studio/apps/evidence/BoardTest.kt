package studio.apps.evidence

import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinFilter
import studio.apps.evidence.board.PinSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class BoardTest {
    @Test
    fun localSourceKeysMayRepeatInOtherEpisodesOrConversations() {
        val source = PinSource("row", "Desk", "chat", "one")
        val pin = HeldPin("mine", "Item", "Short", source, true)
        val next = pin.copy(key = "next", source = source.copy(episode = "two"), player = false)
        val other = next.copy(key = "other", source = source.copy(thread = "log"))
        val board = BoardState(listOf(pin, next, other))
        assertEquals(listOf(pin), board.filter(PinFilter.Mine))
    }

    @Test
    fun newGrantReusesExistingCardsAndFiltersOnlyHeldItems() {
        val first = HeldPin("a", "Note", "One", PinSource("a", "Note", null, "first"), true)
        val next = HeldPin("b", "Call", "Two", PinSource("b", "Phone", "work", "second"), false)
        val held = mutableListOf(first)
        val before = BoardState(held)
        held.add(next)
        val after = BoardState(held)
        held.clear()
        assertEquals(listOf(first), before.newest)
        assertSame(before["a"], after["a"])
        assertEquals(listOf(next, first), after.newest)
        assertEquals(listOf(first), after.filter(PinFilter.Mine))
        assertEquals(listOf(next), after.filter(PinFilter.Thread("work")))
        assertTrue(after.filter(PinFilter.Episode("future")).isEmpty())
    }
}
