package studio.ui.phone

import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BadgeCounts
import studio.ui.phone.notify.Leading
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NotificationCenter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class LeadingTest {
    private val row = Arrival(2L, "target", "Sender", "Message")

    @Test
    fun persistsAcrossOtherScreensAfterTheBannerLeaves() {
        val empty = Leading<String>()
        assertNull(empty.advance(row, "other", row, false).pill)
        for (focus in listOf("thread", null, "app")) {
            val shown = empty.advance(row, focus, null, false)
            assertEquals(row, shown.pill)
            assertTrue(shown.homeDot)
            assertEquals("target", shown.tap())
            assertNull(shown.advance(row, "target", null, false).tap())
        }
    }

    @Test
    fun consumesNudgeEvenWhenReadingHistory() {
        val initial = Leading<String>().advance(row, null, null, false, 10L)
        assertTrue(initial.pulse)
        assertFalse(initial.advance(row, null, null, false, 10L).pulse)
        val reading = initial.advance(row, null, null, true, 11L)
        assertEquals(row, reading.pill)
        assertFalse(reading.pulse)
        assertFalse(reading.advance(row, null, null, false, 11L).pulse)
        assertFalse(reading.advance(null, null, null, false, 12L).homeDot)
    }

    @Test
    fun aPlayerTurnDoesNotAppearAsAnIncomingBanner() {
        val input = row.copy(yourTurn = true)
        val center = NotificationCenter<String>().advance(NoticeSelection(listOf(input), badges = BadgeCounts()), 0L)
        assertNull(center.banner)
    }
}
