package studio.ui.phone

import studio.ui.phone.notify.BannerBurst
import kotlin.test.Test
import kotlin.test.assertEquals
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
    fun oneTickPerLineAndNoInventedFragments() {
        assertEquals(1, burst.ticks(-1L, 0L))
        assertEquals(0, burst.ticks(0L, 349L))
        assertEquals(3, burst.ticks(349L, 2_000L))
        assertEquals(0, burst.ticks(2_000L, 2_000L))
        assertTrue(BannerBurst("unquoted words").visible(0L).isEmpty())
        assertTrue(BannerBurst("\"broken").visible(0L).isEmpty())
    }
}
