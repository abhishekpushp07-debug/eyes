package studio.ui.phone

import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.ReminderRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class ReminderRowTest {
    @Test
    fun dismissalLeavesTheOriginalThreadRecord() {
        val thread = ThreadId("open")
        val reminder = ReminderRow(5L, "Alarm", StoryClock(780), thread)
        val dismissed = mutableSetOf<Long>()
        val target = NoticeTarget.Reminder(reminder)
        assertEquals("“Alarm”", reminder.quoted)
        assertEquals("13:00", reminder.clock)
        repeat(2) { target.tap({ error("Reminders do not navigate") }, dismissed::add) }
        assertEquals(setOf(5L), dismissed)
        assertEquals("“Alarm” · 13:00", target.row.pill(thread))
        assertNull(target.row.pill(ThreadId("elsewhere")))
    }

    @Test
    fun noThreadProducesNoPill() {
        val reminder = ReminderRow(7L, "Alarm", StoryClock(0), null)
        assertNull(reminder.pill(ThreadId("later")))
    }
}
