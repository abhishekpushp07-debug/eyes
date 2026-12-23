package studio.ui.phone

import studio.ui.phone.notify.Announcement
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BadgeCounts
import studio.ui.phone.notify.BannerWindow
import studio.ui.phone.notify.NoticeAction
import studio.ui.phone.notify.NoticeLabels
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.NotifyA11y
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class NotifyA11yTest {
    private val row = Arrival(4L, "thread", "Sender", "New")
    private val labels = NotifyA11y(NoticeLabels("opens chat", "dismiss") { "new message from $it" })

    @Test
    fun labelsReflectActionAndAnnouncementIdentity() {
        assertEquals("Sender, New", labels.banner(row))
        assertEquals("Sender, New, opens chat", labels.lock(row, NoticeAction.OPEN_CHAT))
        assertEquals("Sender, New, dismiss", labels.lock(row, NoticeAction.DISMISS))
        assertEquals("new message from Sender", labels.pill(row))
        val first = Announcement().announce(row)
        assertEquals(row.seq, first.lastSequence)
        assertSame(first, first.announce(row))
    }

    @Test
    fun focusedBannerDefersTimeoutAndReplacementUntilFocusLeaves() {
        val input = NoticeSelection(listOf(row), BadgeCounts())
        val first = NotificationCenter<String>().advance(input, 0L)
        val focused = BannerWindow(accessibilityFocus = row.seq)
        val held = first.advance(input, 10_000L, focused)
        assertEquals(row, held.banner)
        assertNull(held.advance(input, 10_001L).banner)
        val second = row.copy(seq = 5L)
        val two = input.copy(notices = listOf(row, second))
        val queue = first.advance(two, 4_500L, focused)
        assertEquals(row, queue.banner)
        assertEquals(second, queue.advance(two, 4_501L).banner)
    }
}
