package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.cross.CaseBoard
import studio.surfaces.cross.ExhibitTray

/** JVM presentation states only. PhoneSmall rendering remains open. */
internal class CaseBoardShotsTest {
    @Test fun quotedDemandFourCardsAndTwoNumberedSlots() {
        val cards = mutableListOf("A", "B", "C", "D")
        val board = CaseBoard("Q", "  P…\n", ExhibitTray(cards))
        cards.clear()
        assertEquals("Q", board.asker)
        assertEquals("  P…\n", board.demand)
        assertEquals(listOf("A", "B", "C", "D"), board.tray)
        assertTrue(board.place("B"))
        assertTrue(board.place("D"))
        assertEquals(listOf(1 to "B", 2 to "D"), board.slots.mapIndexed { i, key -> i + 1 to key })
        assertEquals(listOf("A", "C"), board.tray)
        assertEquals(board.slots, board.answer?.items)
    }
}
