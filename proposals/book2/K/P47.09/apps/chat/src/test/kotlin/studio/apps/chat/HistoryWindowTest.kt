package studio.apps.chat

import studio.apps.chat.live.HistoryHit
import studio.apps.chat.live.HistoryPages
import studio.apps.chat.live.HistoryText
import studio.apps.chat.live.HistoryWindow
import studio.apps.chat.live.SeasonIndex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class HistoryWindowTest {
    private val sizes = List(40) { if (it == 0) 3050 else 50 }

    private fun stress() = sequence {
        for ((thread, count) in sizes.withIndex()) {
            repeat(count) { row ->
                yield(HistoryText(HistoryHit(thread, row), "T$thread R$row t$thread EXTRA${thread}N$row"))
            }
        }
    }

    @Test
    fun liteRoundTripPreservesReverseAnchorAndVariableHeightPixels() {
        val source = List(sizes.first()) { HistoryHit(0, it) }
        val window = HistoryWindow<HistoryHit>(HistoryPages.Lite)
        val pixels = IntArray(source.size + 1)
        for (i in source.indices.reversed()) pixels[i] = pixels[i + 1] + 18 + i % 91
        var loads = 0
        var peak = 0
        fun load(start: Int, count: Int): List<HistoryHit> {
            loads++
            assertTrue(count in 1..24)
            assertTrue(window.size + count <= 48)
            return source.subList(start, start + count)
        }
        var pos = assertNotNull(window.focus(source.size, source.lastIndex, 7, ::load))
        val initial = pixels[window[pos.index].ordinal + 1] + pos.offsetPx
        for (step in listOf(1, -1)) {
            repeat(source.lastIndex) {
                val next = pos.index + step
                val anchor = window[next]
                val offset = (7 + source.lastIndex - anchor.ordinal) % 18
                val before = pixels[anchor.ordinal + 1] + offset
                pos = assertNotNull(window.focus(source.size, window.ordinalAt(next), offset, ::load))
                peak = maxOf(peak, window.size)
                assertSame(anchor, window[pos.index])
                assertEquals(before, pixels[window[pos.index].ordinal + 1] + pos.offsetPx)
                assertTrue(window.size <= 48)
            }
            assertEquals(if (step == 1) 0 else source.lastIndex, window[pos.index].ordinal)
        }
        assertEquals(initial, pixels[window[pos.index].ordinal + 1] + pos.offsetPx)
        assertEquals(48, peak)
        assertTrue(loads < 270)
        println("lite_peak=$peak sweeps=2 reads=$loads drift_px=0")
    }

    @Test
    fun oneIndexForFortyThreadsJumpsDirectlyToTheHit() {
        val index = SeasonIndex()
        assertEquals(5000, sizes.sum())
        assertTrue(index.rebuild(stress()))
        assertTrue(index.bytes() in 1L until 3_000_000L)
        val hits = mutableListOf<HistoryHit>()
        assertTrue(index.find("t0", hits::add))
        assertEquals(List(3050) { HistoryHit(0, it) }, hits)
        hits.clear()
        assertTrue(index.find("r9", hits::add))
        assertEquals(List(40) { HistoryHit(it, 9) }, hits)
        val hit = hits.first()
        val window = HistoryWindow<HistoryHit>(HistoryPages.Lite)
        val reads = mutableListOf<IntRange>()
        fun load(first: Int, count: Int): List<HistoryHit> {
            reads.add(first until first + count)
            return List(count) { HistoryHit(hit.thread, first + it) }
        }
        assertNotNull(window.focus(3050, 3049, 0, ::load))
        reads.clear()
        val target = assertNotNull(window.focus(3050, hit.ordinal, 0, ::load))
        assertEquals(hit, window[target.index])
        assertEquals(listOf(0..23, 24..47), reads)
        println("threads=40 rows=5000 index_payload=${index.bytes()} far_pages=${reads.size}")
    }

    @Test
    fun partialTailAppendAndCloseKeepOnlyThePreview() {
        for (tier in HistoryPages.entries) {
            val window = HistoryWindow<Int>(tier)
            val reads = mutableListOf<Int>()
            fun load(start: Int, count: Int): List<Int> {
                reads.add(count)
                return List(count) { it + start }
            }
            assertNull(window.focus(0, 0, 0, ::load))
            assertTrue(reads.isEmpty())
            val original = assertNotNull(window.focus(7, 5, 8, ::load))
            val anchor = window.ordinalAt(original.index)
            val restored = assertNotNull(window.focus(9, anchor, original.offsetPx, ::load))
            assertEquals(listOf(7, 2), reads)
            assertEquals(3, restored.index)
            assertEquals(8, restored.offsetPx)
            assertEquals(5, window[restored.index])
            assertNotNull(window.focus(Int.MAX_VALUE, Int.MAX_VALUE - 1, 0, ::load))
            assertEquals(2 * tier.rows, window.size)
            assertEquals(Int.MAX_VALUE - 1, window[0])
            window.close("P")
            assertEquals(0, window.size)
            assertEquals("P", window.preview)
        }
    }

    @Test
    fun shortOrInterruptedReadsCannotPublishMixedRows() {
        val window = HistoryWindow<Int>(HistoryPages.Lite)
        fun load(start: Int, count: Int) = List(count) { start + it }
        assertNotNull(window.focus(1000, 800, 0, ::load))
        assertNull(window.focus(1000, 50, 0) { start, n -> load(start, if (start == 24) n else 0) })
        assertEquals(0, window.size)
        val interruption = IllegalStateException()
        val error = runCatching {
            window.focus(1000, 0, 0) { start, n -> if (start == 0) load(start, n) else throw interruption }
        }.exceptionOrNull()
        assertSame(interruption, error)
        assertEquals(0, window.size)
        assertNotNull(window.focus(1000, 0, -1, ::load)).also { assertEquals(0, it.offsetPx) }
    }

    @Test
    fun exactFoldedTokensSurviveOnlyWithinTheBudget() {
        val index = SeasonIndex()
        val hit = HistoryHit(3, 4)
        assertTrue(index.rebuild(sequenceOf(HistoryText(hit, "Å0 å0, Δ5"))))
        val result = mutableListOf<HistoryHit>()
        assertTrue(index.find("å0", result::add))
        assertTrue(index.find("δ5", result::add))
        assertTrue(index.find("å", result::add))
        assertEquals(listOf(hit, hit), result)
        index.trim(index.bytes())
        assertTrue(index.find("δ5", result::add))
        index.trim(index.bytes() - 1)
        assertEquals(0L, index.bytes())
        assertFalse(index.find("δ5", result::add))
        assertTrue(index.rebuild(sequenceOf(HistoryText(hit, "J"))))
        assertFalse(index.rebuild(sequenceOf(HistoryText(hit, "K".repeat(3_000_000)))))
        assertFalse(index.find("J", result::add))
        assertEquals(0L, index.bytes())
    }
}
