package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import studio.kernel.AssetId
import studio.script.compiler.delivery.ClipBytes
import studio.script.compiler.delivery.cutVideoUnits
import studio.script.compiler.report.videoBudget

class VideoBudgetTest {
    private fun clip(name: String, small: Long, large: Long = 1) = ClipBytes(AssetId(name), small, large)

    @Test fun nineMegabytesNamesTwoHeaviestAndPrintsInDevelopment() {
        val clips = listOf(clip("c", 2_000_000), clip("b", 3_000_000), clip("a", 4_000_000))
        val episodes = listOf(cutVideoUnits(2, "base", clips))
        val release = videoBudget(episodes, null, true)
        val dev = videoBudget(episodes, null, false)
        assertFalse(release.passed)
        assertTrue(dev.passed)
        assertEquals(release.table, dev.table)
        assertEquals("2 small 9000000 8000000 OVER a=4000000 b=3000000", dev.table.lines()[1])
        print(dev.table)
    }

    @Test fun filmHasAnIndependentTitleLimit() {
        for (weight in listOf(12_000_001L, 13_000_000L)) {
            assertFalse(videoBudget(emptyList(), weight, true).passed)
            assertTrue("title film $weight 12000000 OVER" in videoBudget(emptyList(), weight, false).table)
        }
    }

    @Test fun exactCapsPassPerEpisodeButOneByteMoreFails() {
        val exact = clip("x", 8_000_000, 24_000_000)
        val one = cutVideoUnits(1, "first", listOf(exact))
        fun report(two: ClipBytes) = videoBudget(listOf(cutVideoUnits(2, "next", listOf(two)), one), 12_000_000, true)
        assertTrue(report(exact).passed)
        assertFalse(report(exact.copy(small = exact.small + 1)).passed)
        assertFalse(report(exact.copy(large = exact.large + 1)).passed)
    }

    @Test fun heavyLargeFilesRankByTheirOwnBytesWithStableTies() {
        val clips = listOf(clip("z", 20, 9_000_000), clip("b", 1, 9_000_000), clip("a", 3, 9_000_000))
        fun report(files: List<ClipBytes>) = videoBudget(listOf(cutVideoUnits(3, "own", files)), null, true)
        val result = report(clips)
        assertEquals(result, report(clips.reversed()))
        assertEquals("3 large 27000000 24000000 OVER a=9000000 b=9000000", result.table.lines()[2])
        assertFalse(result.passed)
    }

    @Test fun totalsCannotWrapOrBeOffsetByInvalidInputs() {
        val files = listOf(clip("x", Long.MAX_VALUE), clip("y", 1))
        val report = videoBudget(listOf(cutVideoUnits(1, "own", files)), null, true)
        assertFalse(report.passed)
        assertTrue("9223372036854775808" in report.table)
        assertFailsWith<IllegalArgumentException> { videoBudget(emptyList(), -1, false) }
        for (bad in listOf(clip("x", -1), clip("x", 3, 0), clip("bad\nname", 1))) {
            assertFailsWith<IllegalArgumentException> { cutVideoUnits(1, "own", listOf(bad)) }
        }
    }
}
