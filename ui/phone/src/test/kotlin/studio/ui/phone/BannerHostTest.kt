package studio.ui.phone

import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BadgeCounts
import studio.ui.phone.notify.BannerAction
import studio.ui.phone.notify.BannerGesture
import studio.ui.phone.notify.BannerHost
import studio.ui.phone.notify.BannerWindow
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.PhoneColumn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BannerHostTest {
    private val notice = Arrival(SEQ, "thread", "A", "Line")
    private val input = NoticeSelection(listOf(notice), BadgeCounts())
    private val shown = NotificationCenter<String>().advance(input, START)

    @Test
    fun exitBeginsAtFourSecondsAndStaleGesturesAreIgnored() {
        assertEquals(notice, shown.advance(input, BEFORE).banner)
        val expired = shown.advance(input, EXPIRED)
        assertNull(expired.banner)
        val host = BannerHost(shown.banner).present(expired.banner)
        assertEquals(BannerAction.Open("thread"), host.gesture(SEQ, BannerGesture.TAP))
        assertNull(host.animationEnded(SEQ).gesture(SEQ, BannerGesture.TAP))
    }

    @Test
    fun swipeDismissesOnlyOverlay() {
        val host = BannerHost(shown.banner)
        for (swipe in listOf(BannerGesture.SWIPE_UP, BannerGesture.SWIPE_SIDEWAYS)) {
            assertEquals(BannerAction.DismissOverlay(SEQ), host.gesture(SEQ, swipe))
        }
        assertNull(host.gesture(SEQ, BannerGesture.SWIPE_DOWN))
        val result = shown.advance(input, START, BannerWindow(dismissed = SEQ))
        assertNull(result.banner)
        assertEquals(shown.lockStack, result.lockStack)
        assertEquals(shown.badges, result.badges)
    }

    @Test
    fun onlyBannerBoundsAreInteractive() {
        val column = PhoneColumn(LEFT, WIDTH, TOP, BOTTOM)
        assertTrue(column.contains(LEFT, TOP, HEIGHT))
        assertFalse(column.contains(LEFT + WIDTH, TOP, HEIGHT))
        assertFalse(column.contains(LEFT, TOP + HEIGHT, HEIGHT))
        assertFalse(column.contains(LEFT, BOTTOM, BOTTOM))
    }

    private companion object {
        const val SEQ = 7L
        const val START = 0L
        const val BEFORE = 3_999L
        const val EXPIRED = 4_000L
        const val LEFT = 10
        const val WIDTH = 240
        const val TOP = 32
        const val BOTTOM = 450
        const val HEIGHT = 80
    }
}
