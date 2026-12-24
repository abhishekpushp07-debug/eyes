package studio.ui.phone

import studio.kernel.StoryInstant
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.notify.BannerBurst
import studio.ui.phone.notify.BannerWindow
import studio.ui.phone.notify.BurstPlayback
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NotificationCenter
import kotlin.test.Test
import kotlin.test.assertEquals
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
        assertEquals(listOf("d", "c", "b · b"), burst.visible(1_399L).map { it.text })
        assertEquals(1f, burst.visible(700L).first().scale)
        assertTrue(burst.visible(700L).last().scale < burst.visible(700L)[1].scale)
        assertTrue(burst.visible(-1L).isEmpty())
        assertTrue(burst.visible(1_400L).isEmpty())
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
                assertEquals(time + 350L, active.deadlineMs)
            }
            assertNull(active.advance(selection, BannerWindow(), 1_500L))
            assertNull(active.deadlineMs)
            assertNull(active.advance(selection, BannerWindow(), 1_501L))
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
