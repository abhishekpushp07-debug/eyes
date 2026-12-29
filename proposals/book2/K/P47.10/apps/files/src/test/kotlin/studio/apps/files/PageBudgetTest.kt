package studio.apps.files

import studio.apps.files.doc.PageBudget
import studio.apps.files.doc.PageLimit
import studio.apps.files.doc.ScanRegion
import studio.apps.files.doc.scanRegion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PageBudgetTest {
    private val heights = IntArray(60) { 850 + it * 13 }
    private val allow: (Long, () -> Unit) -> Boolean = { _, allocate ->
        allocate()
        true
    }

    @Test
    fun liteKeepsOneRecordingDuringBothSweepsAndAllMeasuredOffsetsAfterRelease() {
        val live = mutableSetOf<Int>()
        val budget = PageBudget<Int>(PageLimit.Lite, heights, 9_000_000, allow, { 80L }) {
            assertTrue(live.remove(it))
        }
        val offsets = heights.runningFold(0L) { top, height -> top + height }
        heights.fill(1)
        var draws = 0
        for (page in heights.indices + heights.indices.reversed()) {
            budget.viewport(page..page, { 100L }) {
                assertTrue(live.isEmpty())
                assertEquals(100L, budget.bytes())
                live.add(it)
                draws++
                it
            }
            assertEquals(setOf(page), live)
            assertEquals(page, budget[page])
            assertEquals(80L, budget.bytes())
            budget.trim(0)
            assertEquals(offsets.last(), budget.extentPx)
            for (i in offsets.indices) assertEquals(offsets[i], budget.topPx(i))
        }
        assertEquals(119, draws)
        budget.close()
        assertTrue(live.isEmpty())
        assertEquals(0L, budget.bytes())
        assertEquals(offsets.last(), budget.extentPx)
    }

    @Test
    fun jumpsLoadOnlyNeighborsAndPressurePreservesEveryVisiblePage() {
        for ((tier, count) in PageLimit.entries.zip(listOf(1, 3, 5, 7))) {
            val live = mutableSetOf<Int>()
            val budget = PageBudget<Int>(tier, heights, 100L, allow, { 1L }) { assertTrue(live.remove(it)) }
            var loads = 0
            fun move(range: IntRange) = budget.viewport(range, { 1L }) {
                assertTrue(live.add(it))
                assertTrue(live.size <= count)
                loads++
                it
            }
            move(0..0)
            assertEquals((0 until count).toSet(), live)
            move(59..59)
            assertEquals((60 - count..59).toSet(), live)
            assertEquals(count * 2, loads)
            move(30..31)
            budget.trim(0)
            assertEquals(if (count == 1) setOf(30) else setOf(30, 31), live)
            budget.close()
            assertTrue(live.isEmpty())
        }
    }

    @Test
    fun admissionRefusalAndOverrunsLeaveNoUnpaidRecording() {
        var refused = true
        val released = mutableListOf<Long>()
        val budget = PageBudget<Long>(PageLimit.Lite, heights, Long.MAX_VALUE, { n, action ->
            !refused && allow(n, action)
        }, { it }, { released.add(it) })
        budget.viewport(0..0, { 1L }) { error("denied") }
        refused = false
        budget.viewport(0..0, { 12_000_001L }) { error("too large") }
        budget.viewport(0..0, { 320L }) { 321L }
        assertEquals(listOf(321L), released)
        assertNull(budget[0])
        assertFailsWith<IllegalStateException> { budget.viewport(0..0, { 320L }) { error("interrupted") } }
        assertEquals(0L, budget.bytes())
        budget.viewport(0..0, { 320L }) { 288L }
        assertEquals(288L, budget.bytes())
        budget.close()
        assertEquals(listOf(321L, 288L), released)
    }

    @Test
    fun visibleRecordingsDisplaceColdNeighborsUnderTheByteLimit() {
        val cache = PageBudget<Int>(PageLimit.Floor, heights, 6L, allow, { if (it == 2) 5L else 2L }, {})
        fun show(i: Int) = cache.viewport(i..i, { if (it == 2) 5L else 2L }, { it })
        show(0)
        assertEquals(4L, cache.bytes())
        show(2)
        assertEquals(5L, cache.bytes())
        assertEquals(2, cache[2])
        assertNull(cache[1])
        assertNull(cache[3])
    }

    @Test
    fun loupeAndZoomClipAtEdgesAndNeverRequestTheCompleteSource() {
        fun request(x: Int, y: Int, z: Double, loupe: Boolean) = scanRegion(4000, 3000, x, y, 200, 200, z, loupe)
        assertEquals(ScanRegion(950, 450, 1050, 550), request(1000, 500, 1.0, true))
        assertEquals(ScanRegion(950, 450, 1050, 550), request(1000, 500, 2.0, false))
        assertEquals(ScanRegion(0, 0, 25, 25), request(0, 0, 2.0, true))
        for (i in 0 until 60) {
            val x = 3999 * i / 59
            val y = 2999 * i / 59
            val region = assertNotNull(request(x, y, 1.0 + i / 30.0, true))
            assertTrue(x in region.left until region.right && y in region.top until region.bottom)
            assertTrue((region.right - region.left) * (region.bottom - region.top) <= 10_000)
        }
        assertNull(scanRegion(20, 20, 10, 10, 100, 100, 2.0, false))
        assertNull(request(-1, 0, 2.0, true))
        assertNull(request(1, 1, Double.NaN, true))
        val edge = Int.MAX_VALUE
        assertEquals(ScanRegion(edge - 51, 0, edge, 50), scanRegion(edge, edge, edge - 1, 0, 200, 200, 2.0, false))
    }
}
