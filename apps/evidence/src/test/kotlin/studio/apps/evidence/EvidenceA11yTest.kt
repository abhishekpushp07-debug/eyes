package studio.apps.evidence

import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class EvidenceA11yTest {
    @Test
    fun actionIsUniformAndGrantAnnouncementsAreIdempotent() {
        val actions = listOf("line", "anchor", "other").map { attachAction(true, "Attach") }
        assertEquals(setOf("Attach"), actions.toSet())
        assertNull(attachAction(false, "Attach"))
        val spoken = mutableListOf<String>()
        val events = GrantAnnouncements(START)
        for (cursor in listOf(START, GRANT, GRANT, START)) {
            events.announce(cursor, "Note", { "Saved: $it" }, spoken::add)
        }
        assertEquals(listOf("Saved: Note"), spoken)
    }

    @Test
    fun tileReadsVisibleFactsOnly() {
        val pin = HeldPin("id", "Note", "Long detail", PinSource("source", "Desk", null, "one"), false)
        assertEquals("Note, Desk", tileDescription(pin, false, "Used"))
        assertEquals("Note, Desk, Used", tileDescription(pin, true, "Used"))
    }

    private companion object {
        const val START = 0L
        const val GRANT = 1L
    }
}
