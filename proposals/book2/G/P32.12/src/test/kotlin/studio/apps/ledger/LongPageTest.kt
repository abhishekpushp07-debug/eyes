package studio.apps.ledger

import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.ledger.page.LongPage
import studio.apps.ledger.page.PageRun
import studio.apps.ledger.page.PageRun.Blank
import studio.apps.ledger.page.PageRun.LineBreak
import studio.apps.ledger.page.PageRun.Text

internal class LongPageTest {
    private val bank = listOf("unit", "unit unit unit unit", "unit unit", "?")
    private val runs = buildList {
        var id = 0
        for (count in listOf(3, 4, 3, 3)) {
            if (id > 0) add(LineBreak)
            repeat(count) {
                add(Text("unit unit unit "))
                add(Blank(id++))
                add(Text(". "))
            }
        }
    }

    private fun page(
        scale: Double = 1.0,
        input: List<PageRun> = runs,
        width: Int = 360,
        select: (Int) -> Unit = {},
    ) = LongPage(
        input, bank, width, 640, 64, 160,
        measureText = { ceil(it.length * 8 * scale).toInt() },
        measureEntry = { ceil(it.length * 10 * scale).toInt() },
        select = select,
    )

    @Test
    fun thirteenWholeEqualBlanksAtBothSmallPhoneScales() {
        for (scale in listOf(1.0, 1.3)) {
            val boxes = page(scale).boxes
            assertEquals(runs.filterNot { it == LineBreak }, boxes.map { it.run })
            val blanks = boxes.filter { it.run is Blank }
            assertEquals(13, blanks.size)
            assertEquals(setOf(ceil(190 * scale).toInt()), blanks.map { it.widthPx }.toSet())
            assertTrue(boxes.all { it.offsetPx + it.widthPx <= 360 })
            for ((left, right) in boxes.zipWithNext()) {
                if (left.line == right.line) assertEquals(left.offsetPx + left.widthPx, right.offsetPx)
            }
        }
    }

    @Test
    fun overflowHasItsOwnRowAndKeepsTheClosingMark() {
        val input = listOf(Text("unit unit "), Blank(0), Text("."), Text("unit"))
        for (width in listOf(250, 190, 130)) {
            val boxes = page(input = input, width = width).boxes
            assertEquals(listOf(0, 1, 1, 2), boxes.map { it.line })
            assertEquals(190, boxes[1].widthPx)
            assertEquals(0, boxes[1].offsetPx)
            assertEquals(190, boxes[2].offsetPx)
        }
    }

    @Test
    fun navigationRevealsEveryBlankInBothDirections() {
        for (scale in listOf(1.0, 1.3)) {
            val visits = mutableListOf<Int>()
            val page = page(scale) { visits.add(it) }
            page.dragBankBy(-160)
            for (index in 0..12) {
                assertTrue(page.next())
                assertEquals(index, visits.last())
                assertVisible(page, index)
            }
            assertFalse(page.next())
            for (index in 11 downTo 0) {
                assertTrue(page.previous())
                assertEquals(index, visits.last())
                assertVisible(page, index)
            }
            assertFalse(page.previous())
            assertEquals(25, visits.size)
        }
    }

    @Test
    fun dockIsFixedAndExpansionPreservesVisibleFocus() {
        val page = page(1.3)
        assertTrue(page.focus(12))
        assertVisible(page, 12)
        page.dragBankBy(-50)
        assertEquals(430, page.bankTopPx)
        page.dragBankBy(Int.MIN_VALUE)
        assertEquals(320, page.bankTopPx)
        assertVisible(page, 12)
        page.scrollBy(Int.MIN_VALUE)
        assertEquals(0, page.scrollPx)
        assertEquals(320, page.bankTopPx)
        page.dragBankBy(Int.MAX_VALUE)
        assertEquals(480, page.bankTopPx)
        assertEquals(0, page.scrollPx)
        page.scrollBy(Int.MAX_VALUE)
        assertVisible(page, 12)
        assertEquals(480, page.bankTopPx)
    }

    @Test
    fun positionsFollowRunOrderAndCountingOnlyUsesPresence() {
        val visits = mutableListOf<Int>()
        val page = page(input = listOf(Blank(1), Blank(2), Blank(0))) { visits.add(it) }
        assertTrue(page.previous())
        assertTrue(page.focus(1))
        assertFalse(page.focus(99))
        assertTrue(page.next())
        assertEquals(listOf(0, 1, 2), visits)
        assertEquals(3, page.remaining(emptyList()))
        assertEquals(1, page.remaining(listOf("?", null, "unit")))
        assertEquals(0, page.remaining(listOf("unit", "unit", "unit")))
        assertEquals(7, page().remaining(List(13) { if (it < 6) "unit" else null }))
    }

    @Test
    fun emptyPageHasNoSelectionOrScroll() {
        val page = page(input = emptyList()) { error("no selectable blank") }
        assertFalse(page.previous())
        assertFalse(page.next())
        assertFalse(page.focus(0))
        page.scrollBy(300)
        assertEquals(0, page.scrollPx)
        assertEquals(0, page.remaining(emptyList()))
    }

    private fun assertVisible(page: LongPage, position: Int) {
        val box = page.boxes.single { it.run == Blank(position) }
        val top = box.line * 64 - page.scrollPx
        assertTrue(top >= 0 && top + 64 <= page.bankTopPx)
    }
}
