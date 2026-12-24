package studio.ui.phone

import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.ui.phone.notify.ReminderRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class ReminderRowTest {
    @Test
    fun dismissalLeavesTheOriginalThreadRecord() {
        val thread = ThreadId("open")
        val reminder = ReminderRow(5L, "Alarm", StoryClock(780), thread)
        assertFalse(reminder.dismissed)
        assertEquals("“Alarm”", reminder.quoted)
        assertEquals("13:00", reminder.clock)
        val tapped = reminder.tap()
        assertTrue(tapped.dismissed)
        assertEquals("“Alarm” · 13:00", tapped.pill(thread))
        assertNull(tapped.pill(ThreadId("elsewhere")))
        assertEquals(tapped, tapped.tap())
    }

    @Test
    fun noThreadProducesNoPill() {
        val reminder = ReminderRow(7L, "Alarm", StoryClock(0), null)
        assertNull(reminder.pill(ThreadId("later")))
    }
}
