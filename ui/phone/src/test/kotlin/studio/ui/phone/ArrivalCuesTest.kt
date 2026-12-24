package studio.ui.phone

import studio.kernel.StoryInstant
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.ArrivalCues
import studio.ui.phone.notify.BannerBurst
import studio.ui.phone.notify.BurstFrame
import studio.ui.phone.notify.CueKey
import studio.ui.phone.notify.NoticeFrame
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeKind
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.Situation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// All sequence keys and times below identify independent test occurrences.
@Suppress("MagicNumber")
internal class ArrivalCuesTest {
    private val delivery = ArrivalCues(NoticeProgram(emptyList(), true).title)
    private val row = Arrival<NoticeTarget>(6L, NoticeTarget.Open(group), "Room", "Hi")
    private val rows = listOf(NoticeGroup(row, 1))
    private val frame =
        NoticeFrame(1L, NotificationCenter(lockStack = rows), lock = LockScreen(StoryInstant(60L), rows))

    @Test
    fun badgeAndLifecycleRefreshDoNotRepeatAnArrival() {
        val key = CueKey(NoticeKind.GROUP, Situation.LOCKED)
        assertEquals(key, delivery.visible(frame))
        assertNull(delivery.visible(frame.copy()))
        assertNull(delivery.visible(NoticeFrame(1L, NotificationCenter(banner = row))))
        val missed = row.copy(seq = 7L, glyph = "call.missed")
        val banner = NoticeFrame(1L, NotificationCenter(banner = missed))
        assertEquals(CueKey(NoticeKind.MISSED_CALL, Situation.ELSEWHERE), delivery.visible(banner))
        assertEquals(key, delivery.visible(frame.copy(playback = 2L)))
    }

    @Test
    fun theStackTicksOnlyOnNewRows() {
        val lines = BannerBurst(listOf("first", "second", "third"))
        for (time in listOf(0L, 350L, 700L)) {
            val active = NoticeFrame(1L, burst = BurstFrame(4, lines.visible(time)))
            assertEquals(CueKey(NoticeKind.BURST, Situation.ELSEWHERE), delivery.visible(active))
            assertNull(delivery.visible(active))
        }
    }
}
