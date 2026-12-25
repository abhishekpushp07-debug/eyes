package studio.ui.phone

import studio.kernel.StoryInstant
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BadgeCounts
import studio.ui.phone.notify.BannerBurst
import studio.ui.phone.notify.BannerWindow
import studio.ui.phone.notify.BurstPlayback
import studio.ui.phone.notify.NoticePresentation
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NotificationCenter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class BannerBurstTest {
    private val burst = BannerBurst("ignore \"a\" · \"b · b\" gap \"c\" · \"d\" tail")

    @Test
    fun successiveTicksPushOlderRowsDownAndCollapse() {
        val times = listOf(0L, 350L, 700L, 1_050L)
        assertEquals(listOf("a", "b · b", "c", "d"), times.map { burst.visible(it).first().text })
        assertEquals(listOf("d", "c", "b · b"), burst.visible(3_049L).map { it.text })
        assertEquals(1f, burst.visible(700L).first().scale)
        assertTrue(burst.visible(700L).last().scale < burst.visible(700L)[1].scale)
        assertTrue(burst.visible(-1L).isEmpty())
        assertTrue(burst.visible(3_050L).isEmpty())
    }

    @Test
    fun aRevealedBatchKeepsItsShadeRowsAndBypassesTheOrdinaryQueue() {
        val list = """ignore "Jo: one" then "Jo: two · more" · "Jo: three" · "Jo: four" tail"""
        val batch = Op.Sys(SysEvent("banners", mapOf("list" to list)), StoryInstant(360L))
        NoticePlayback(listOf(Op.Enter(chat), batch), follow = true).use { playback ->
            val selection = playback.select()
            val center = NotificationCenter<NoticeTarget>().advance(selection, 100L)
            assertNull(center.banner)
            assertEquals(4, center.lockStack.single().count)
            val active = BurstPlayback()
            val lines = listOf("Jo: one", "Jo: two · more", "Jo: three", "Jo: four")
            lines.forEachIndexed { index, expected ->
                val time = 100L + 350L * index
                assertEquals(
                    expected,
                    active
                        .advance(selection, BannerWindow(), time)
                        ?.lines
                        ?.first()
                        ?.text,
                )
                val hold = if (index == lines.lastIndex) 2_000L else 350L
                assertEquals(time + hold, active.deadlineMs)
            }
            val last = active.advance(selection, BannerWindow(), 3_149L)
            assertEquals(lines.last(), last?.lines?.first()?.text)
            assertEquals(3_150L, active.deadlineMs)
            assertNull(active.advance(selection, BannerWindow(), 3_150L))
            assertNull(active.deadlineMs)
            assertNull(active.advance(selection, BannerWindow(), 3_151L))
        }
    }

    @Test
    fun adjacentBatchesEachHoldTheLastLineForTwoSecondsInSourceOrder() {
        val playback = BurstPlayback()
        val window = BannerWindow()
        val notices: List<Arrival<NoticeTarget>> =
            (1..3).map { seq ->
                Arrival(seq.toLong() shl Int.SIZE_BITS, NoticeTarget.DismissBurst(seq), "Chats", "Batch $seq")
            }
        val selection =
            NoticeSelection(notices, BadgeCounts(), presentation = NoticePresentation(setOf(1, 2, 3)))
        val first = selection.copy(notices = notices.take(1), presentation = NoticePresentation(setOf(1)))

        assertEquals(1, playback.advance(first, window, 0L)?.sequence)
        assertEquals(1, playback.advance(selection, window, 350L)?.sequence)
        assertEquals(2_000L, playback.deadlineMs)
        assertEquals(1, playback.advance(selection, window, 1_999L)?.sequence)
        assertEquals(2, playback.advance(selection, window, 2_000L)?.sequence)
        assertEquals(2, playback.advance(selection, window, 3_999L)?.sequence)
        assertEquals(3, playback.advance(selection, window, 4_000L)?.sequence)
        assertEquals(3, playback.advance(selection, window, 5_999L)?.sequence)
        assertNull(playback.advance(selection, window, 6_000L))
    }

    @Test
    fun unlockingIntoTheOriginAppKeepsBothKindsOfShadeRow() {
        val list = "\"Desk: display\" \"Work: deliver\""
        val batch = Op.Sys(SysEvent("banners", mapOf("list" to list)), StoryInstant(360L))
        val origin = OpContext.InApp(app)
        NoticePlayback(listOf(Op.Enter(chat), batch), follow = true, locked = true).use { playback ->
            val locked = playback.select()
            assertTrue(locked.locked)
            val (unaddressed, addressed) = locked.notices
            assertIs<NoticeTarget.DismissBurst>(unaddressed.context)
            assertEquals(NoticeTarget.Open(group), addressed.context)

            playback.director.unlock()
            playback.director.focus(origin)
            playback.time.advance(0L)
            val opened = playback.select()
            assertEquals(NoticeTarget.Open(origin), opened.focus)
            assertEquals(locked.notices, opened.notices)
        }
    }

    @Test
    fun oneTickPerLineAndNoInventedFragments() {
        assertEquals(1, burst.ticks(-1L, 0L))
        assertEquals(0, burst.ticks(0L, 349L))
        assertEquals(3, burst.ticks(349L, 2_000L))
        assertEquals(0, burst.ticks(2_000L, 2_000L))
        assertTrue(BannerBurst("unquoted words").visible(0L).isEmpty())
        assertTrue(BannerBurst("\"broken").visible(0L).isEmpty())
    }
}
