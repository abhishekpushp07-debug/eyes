package studio.apps.ledger

import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        current: () -> Boolean = { true },
        select: (Int) -> Unit = {},
    ) = LongPage(
        input, bank, width, 640, 64, 160,
        measureText = { ceil(it.length * 8 * scale).toInt() },
        measureEntry = { ceil(it.length * 10 * scale).toInt() },
        current = current,
        select = select,
    )

    @Test
    fun losingPermissionBetweenHitAndReleaseRetiresThatVisit() {
        val visits = mutableListOf<Int>()
        var granted = true
        val old = page(input = List(13) { Blank(it) }, width = 130, current = { granted }) { visits.add(it) }
        val hit = checkNotNull(old.blankAt(8, 80))
        granted = false
        assertFalse(old.focus(hit))
        granted = true
        assertFalse(old.focus(hit))
        assertFalse(old.next())
        assertFalse(old.previous())
        assertNull(old.blankAt(8, 80))
        assertNull(old.remaining(emptyList()))
        assertTrue(old.boxes.isEmpty())
        old.place { _, _, _, _, _, _, _ -> error("retired frame") }
        assertTrue(visits.isEmpty())
        val fresh = page(current = { granted }) { visits.add(it) }
        assertTrue(fresh.next())
        assertEquals(listOf(0), visits)
    }

    @Test
    fun everyGestureChecksPermissionBeforeMovingTheViewportOrSelection() {
        val actions = listOf<(LongPage) -> Unit>(
            { it.scrollBy(100) }, { it.dragBankBy(-100) }, { it.panBy(10, 25) },
            { assertNull(it.blankAt(8, 80)) }, { assertFalse(it.next()) }, { assertFalse(it.previous()) },
            { assertFalse(it.focus(12)) },
        )
        for (act in actions) {
            var granted = true
            val old = page(input = List(13) { Blank(it) }, width = 130, current = { granted }) { error("selection") }
            granted = false
            act(old)
            granted = true
            assertEquals(0, old.scrollPx)
            assertEquals(480, old.bankTopPx)
            assertNull(old.blankAt(8, 80))
        }
    }

    @Test
    fun selectingOrPaintingCanRevokePermissionBeforeTheNextDelivery() {
        var granted = true
        val old = page(current = { granted }) { granted = false }
        assertFalse(old.next())
        granted = true
        assertFalse(old.next())
        val next = page(current = { granted })
        var draws = 0
        next.place { _, _, _, _, _, _, _ ->
            draws++
            granted = false
        }
        granted = true
        assertEquals(1, draws)
        assertTrue(next.boxes.isEmpty())
    }

    @Test
    fun explicitWithdrawalBetweenEventsOrInsideThePermissionCheckIsFinal() {
        var onCheck: (() -> Unit)? = null
        val old = page(current = {
            onCheck?.invoke()
            true
        }) { error("stale selection") }
        onCheck = old::withdraw
        assertFalse(old.next())
        onCheck = { error("retired view checked permission") }
        assertNull(old.blankAt(8, 80))
        val idle = page()
        idle.withdraw()
        assertFalse(idle.previous())
    }

    @Test
    fun revocationDuringMeasurementStopsForwardingBankAndPaperText() {
        for (limit in listOf(0, 1, bank.size + 1)) {
            var calls = 0
            fun measure(value: String): Int {
                calls++
                return value.length * 10
            }
            val page = LongPage(runs, bank, 360, 640, 64, 160, ::measure, ::measure, { calls < limit }) {
                error("stale selection")
            }
            assertTrue(page.boxes.isEmpty())
            assertEquals(limit, calls)
        }
    }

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
    fun dockAndPaperEdgesClipBothDrawingAndInputDuringScroll() {
        val page = page(input = List(13) { Blank(it) }, width = 130)
        page.scrollBy(16)
        for (bankTop in listOf(480, 320)) {
            page.dragBankBy(bankTop - page.bankTopPx)
            page.panBy(bankTop, Int.MAX_VALUE)
            val visible = mutableListOf<Int>()
            page.place { index, start, top, left, upper, right, bottom ->
                visible.add(index)
                assertEquals(0, start)
                assertEquals(index * 64 - 16, top)
                assertEquals(0, left)
                assertEquals(130, right)
                assertEquals(maxOf(top, 0), upper)
                assertEquals(minOf(top + 64, bankTop), bottom)
                assertEquals(index, page.blankAt(left, upper))
                assertEquals(index, page.blankAt(right - 1, bottom - 1))
                assertNull(page.blankAt(right, upper))
            }
            assertEquals((0..(bankTop + 15) / 64).toList(), visible)
            assertNull(page.blankAt(0, bankTop))
            assertNull(page.blankAt(-1, 0))
            assertNull(page.blankAt(0, -1))
        }
    }

    @Test
    fun overflowingRowsPanIndependentlyAndNavigationRevealsTheStartAgain() {
        val page = page(input = listOf(Blank(0), Text("."), Blank(1)), width = 130)
        fun frame() = buildList {
            page.place { index, start, _, left, _, right, _ -> add(listOf(index, start, left, right)) }
        }
        val initial = listOf(listOf(0, 0, 0, 130), listOf(2, 0, 0, 130))
        assertEquals(initial, frame())
        page.panBy(63, Int.MAX_VALUE)
        page.panBy(63, Int.MAX_VALUE)
        assertEquals(listOf(listOf(0, -68, 0, 122), listOf(1, 122, 122, 130), initial.last()), frame())
        assertEquals(0, page.blankAt(121, 63))
        assertNull(page.blankAt(122, 63))
        assertEquals(1, page.blankAt(122, 64))
        assertTrue(page.previous())
        assertTrue(page.previous())
        assertEquals(initial, frame())
        page.panBy(64, 25)
        assertEquals(listOf(2, -25, 0, 130), frame().last())
        page.panBy(64, Int.MIN_VALUE)
        assertEquals(initial, frame())
    }

    @Test
    fun changingPlacementInsideACallbackStopsTheOldFrame() {
        val page = page(input = List(13) { Blank(it) }, width = 130)
        val changes = listOf<() -> Unit>(
            { page.scrollBy(50) }, { page.dragBankBy(-160) }, { page.panBy(0, 30) }, { page.focus(12) },
        )
        for (change in changes) {
            var calls = 0
            page.place { _, _, _, _, _, _, _ ->
                calls++
                change()
            }
            assertEquals(1, calls)
        }
        assertEquals(12, page.blankAt(0, page.bankTopPx - 1))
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
