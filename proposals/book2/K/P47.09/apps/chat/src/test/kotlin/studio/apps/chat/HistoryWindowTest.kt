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
    fun pressureCancelsPendingReadAndRestoresOnlyTheRequestedAnchor() {
        for (tier in HistoryPages.entries) {
            val window = HistoryWindow<HistoryHit>(tier)
            fun old(from: Int, count: Int) = List(count) { HistoryHit(0, from + it) }
            val pos = assertNotNull(window.focus(500, 231, 13, ::old))
            val ordinal = window.ordinalAt(pos.index)
            window.trim()
            var reads = 0
            assertNull(window.focus(500, ordinal, pos.offsetPx) { from, n ->
                reads++
                window.trim()
                old(from, n)
            })
            assertEquals(1, reads)
            assertEquals(0, window.size)
            val restored = assertNotNull(window.focus(500, ordinal, pos.offsetPx, ::old))
            assertEquals(pos, restored)
            assertEquals(HistoryHit(0, 231), window[restored.index])
            window.trim()
            val replacement = assertNotNull(window.focus(500, ordinal, 4) { from, n ->
                List(n) { HistoryHit(1, from + it) }
            })
            assertEquals(HistoryHit(1, 231), window[replacement.index])
            assertEquals(4, replacement.offsetPx)
            assertEquals(window.capacity, window.size)
        }
    }

    @Test
    fun latePageCannotOverwriteOrClearReplacementAnchor() {
        for (tier in HistoryPages.entries) {
            val window = HistoryWindow<HistoryHit>(tier)
            val replacement = List(500) { HistoryHit(1, it) }
            val interrupted = IllegalStateException()
            for (reply in listOf("full", "short", "throw")) {
                window.close(null)
                var reads = 0
                val result = runCatching {
                    window.focus(500, 12, 3) { first, count ->
                        if (++reads == 2) {
                            window.close(null)
                            val anchor = assertNotNull(window.focus(500, 422, 17) { from, n ->
                                replacement.subList(from, from + n)
                            })
                            assertEquals(17, anchor.offsetPx)
                            assertSame(replacement[422], window[anchor.index])
                            when (reply) {
                                "short" -> return@focus emptyList()
                                "throw" -> throw interrupted
                            }
                        }
                        List(count) { HistoryHit(0, first + it) }
                    }
                }
                if (reply == "throw") assertSame(interrupted, result.exceptionOrNull())
                else assertNull(result.getOrThrow())
                assertEquals(2, reads)
                assertEquals(window.capacity, window.size)
                for (i in 0 until window.size) assertSame(replacement[window.ordinalAt(i)], window[i])
                val anchor = assertNotNull(window.focus(500, 422, 17) { _, _ -> error("lost replacement") })
                assertEquals(422, window.ordinalAt(anchor.index))
                assertEquals(17, anchor.offsetPx)
            }
        }
    }

    @Test
    fun pressureAtEndOfInputStillLimitsThePendingIndex() {
        val index = SeasonIndex()
        val row = HistoryText(HistoryHit(0, 0), "X")
        for (limit in listOf(0L, 16L, 17L)) {
            val built = index.rebuild(sequence {
                yield(row)
                index.trim(limit)
                index.trim(17)
            })
            assertEquals(limit == 17L, built)
            assertEquals(if (built) 17L else 0L, index.bytes())
            assertEquals(built, index.find("X") { assertEquals(row.hit, it) })
        }
    }

    @Test
    fun lateRebuildCannotReplaceANewerIndex() {
        val index = SeasonIndex()
        val latest = HistoryText(HistoryHit(1, 0), "X")
        assertFalse(index.rebuild(sequence {
            yield(HistoryText(HistoryHit(0, 0), "X"))
            assertTrue(index.rebuild(sequenceOf(latest)))
        }))
        val hits = mutableListOf<HistoryHit>()
        assertTrue(index.find("X", hits::add))
        assertEquals(listOf(latest.hit), hits)
    }

    @Test
    fun failedReplacementCannotRestoreOldPositions() {
        val index = SeasonIndex()
        val row = HistoryText(HistoryHit(0, 0), "X")
        val failure = IllegalStateException()
        assertFalse(index.rebuild(sequence {
            yield(row)
            val result = runCatching {
                index.rebuild(sequence {
                    yield(row)
                    throw failure
                })
            }
            assertSame(failure, result.exceptionOrNull())
            yield(row)
            error("read beyond an invalidated row")
        }))
        assertEquals(0L, index.bytes())
        assertFalse(index.find("X") { error("stale position") })
        assertTrue(index.rebuild(sequenceOf(row)))
    }

    @Test
    fun invalidationDuringSearchStopsAtTheCurrentHit() {
        val index = SeasonIndex()
        val rows = List(3) { HistoryText(HistoryHit(0, it), "X") }
        for (replace in listOf(false, true)) {
            assertTrue(index.rebuild(rows.asSequence()))
            val seen = mutableListOf<HistoryHit>()
            assertFalse(index.find("X") {
                seen.add(it)
                if (replace) assertTrue(index.rebuild(sequenceOf(rows.last()))) else index.trim(0)
            })
            assertEquals(listOf(rows.first().hit), seen)
            assertEquals(replace, index.find("X") { assertEquals(rows.last().hit, it) })
        }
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
