package studio.apps.ledger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.ledger.page.PageLayout
import studio.apps.ledger.page.PageRun

internal class PageLayoutTest {
    @Test
    fun allEightGapsHaveTheLongestBankWidthAcrossReflows() {
        val runs = (FIRST until COUNT).flatMap { listOf(PageRun.Text("a "), PageRun.Blank(it)) }
        val longest = "widest"
        val page = PageLayout(runs, listOf("a", longest, "?"), String::length, String::length)
        for (width in listOf(NARROW, NORMAL, WIDE)) {
            val boxes = page.boxes(width)
            assertSame(boxes, page.boxes(width))
            assertEquals(runs, boxes.map { it.run })
            val gaps = boxes.filter { it.run is PageRun.Blank }
            assertEquals(COUNT, gaps.size)
            assertTrue(gaps.all { it.widthPx == longest.length })
            assertTrue(boxes.all { it.offsetPx + it.widthPx <= width })
            assertTrue(
                boxes.zipWithNext().all { (left, right) ->
                    right.line > left.line || right.offsetPx == left.offsetPx + left.widthPx
                },
            )
        }
    }

    @Test
    fun hardBreaksAndOversizedGapsPreserveEveryRun() {
        val runs = listOf(PageRun.Text("a"), PageRun.LineBreak, PageRun.Blank(FIRST), PageRun.Text("b"))
        val entry = "longer than one line"
        val page = PageLayout(runs, listOf(entry), String::length, String::length)
        val boxes = page.boxes(NARROW)
        assertEquals(boxes.indices.toList(), boxes.map { it.line })
        assertTrue(boxes.all { it.offsetPx == FIRST })
        assertEquals(entry.length, boxes.single { it.run is PageRun.Blank }.widthPx)
    }

    @Test
    fun punctuationStaysWithTheGapEvenWhenTheBankContainsALongWord() {
        for (end in listOf(".", "؟", "।", "…")) {
            val gap = PageRun.Blank(FIRST)
            val runs = listOf(PageRun.Text("abc"), gap, PageRun.Text(end), PageRun.Text(" "), gap)
            val bank = listOf("longer than the screen")
            val page = PageLayout(runs, bank, String::length, String::length)
            for (width in listOf(NARROW, NORMAL, WIDE)) {
                val boxes = page.boxes(width)
                val stop = boxes.single { it.run == PageRun.Text(end) }
                val slots = boxes.filter { it.run == gap }
                assertEquals(slots.first().line, stop.line)
                assertEquals(slots.first().widthPx, slots.last().widthPx)
                assertTrue(stop.offsetPx + stop.widthPx <= width)
            }
        }
    }

    private companion object {
        const val FIRST = 0
        const val COUNT = 8
        const val NARROW = 7
        const val NORMAL = 16
        const val WIDE = 27
    }
}
