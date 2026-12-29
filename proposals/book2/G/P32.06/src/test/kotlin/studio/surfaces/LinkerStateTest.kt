package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.cross.GatherBoard
import studio.surfaces.lists.LinkerState
import studio.surfaces.lists.LinkerState.Target
import studio.surfaces.lists.ListLinker
import studio.surfaces.lists.ListLinker.Column
import studio.surfaces.lists.ListLinker.Row
import studio.surfaces.tool.PictureRows

internal class LinkerStateTest {
    private val columns = List(3) { c -> Column("C$c", List(3) { r -> Row(10 * c + r, "word$r") }) }

    @Test fun extendMoveRemoveAndClear() {
        val state = LinkerState(3)
        state.tap(2, 2)
        state.tap(0, 0)
        state.tap(1, 1)
        assertEquals(listOf(mapOf(0 to 0, 1 to 1, 2 to 2)), state.ties)
        state.tap(0, 3)
        assertEquals(listOf(Target(0, 3), Target(1, 1), Target(2, 2)), state.targets())
        state.tap(1, 1)
        assertEquals(listOf(Target(0, 3), Target(2, 2)), state.targets())
        state.untie(0)
        assertTrue(state.ties.isEmpty())
        assertTrue(state.targets().isEmpty())
    }

    @Test fun everyOrderProducesOneIdenticalSetAndOrderedAnswerBar() {
        for (first in 0..2) for (second in 0..2) {
            if (first == second) continue
            val linker = ListLinker(columns)
            val third = 3 - first - second
            assertTrue(linker.tap(first, first))
            assertNull(linker.answer)
            assertTrue(linker.tap(second, second))
            assertTrue(linker.tap(third, third))
            assertEquals(listOf("word0", "word1", "word2"), linker.chips.map { it.words })
            val shown = requireNotNull(linker.answer)
            val sent = mutableListOf<GatherBoard.Answer<Int>>()
            assertTrue(linker.submit(shown, linker.revision) {
                assertFalse(linker.tap(2, 2))
                assertFalse(linker.submit(shown, linker.revision, sent::add))
                sent.add(it)
            })
            assertEquals(listOf(GatherBoard.SetOf(setOf(0, 11, 22))), sent)
            assertFalse(linker.submit(shown, linker.revision, sent::add))
        }
    }

    @Test fun twoSeparateTiesNeverMergeOrResubmitTheFirstOnRemoval() {
        val linker = ListLinker(columns, maxTies = 2, allowNone = true)
        val first = mapOf(2 to 2, 0 to 1)
        assertTrue(linker.tieSelected(first))
        assertFalse(linker.tieSelected(mapOf(2 to 2, 1 to 1)))
        assertTrue(linker.beginTie())
        assertTrue(linker.tap(0, 2))
        assertFalse(linker.beginTie())
        assertTrue(linker.tap(2, 1))
        assertEquals(listOf(first, mapOf(0 to 2, 2 to 1)), linker.ties)
        assertEquals(GatherBoard.SetOf(setOf(2, 21)), linker.answer)
        assertFalse(linker.tieSelected(mapOf(1 to 0, 2 to 0)))
        assertTrue(linker.untie(1))
        assertNull(linker.active)
        assertSame(GatherBoard.Nothing, linker.answer)
        assertTrue(linker.activate(0))
        assertEquals(GatherBoard.SetOf(setOf(1, 22)), linker.answer)
        assertTrue(linker.tieSelected(mapOf(0 to 2, 1 to 0)))
        assertTrue(linker.untie(0))
        assertEquals(0, linker.active)
        assertEquals(GatherBoard.SetOf(setOf(2, 10)), linker.answer)
    }

    @Test fun emptyRequiresPermissionAndFreshPreviewOfTheRightAttempt() {
        assertNull(ListLinker(columns).answer)
        val linker = ListLinker(columns, allowNone = true)
        val revision = linker.revision
        val other = ListLinker(columns, allowNone = true)
        assertFalse(other.submit(GatherBoard.Nothing, revision) { error("foreign preview") })
        assertTrue(linker.tap(1, 0))
        assertNull(linker.answer)
        assertTrue(linker.tap(1, 0))
        assertFalse(linker.submit(GatherBoard.Nothing, revision) { error("old empty preview") })
        assertTrue(linker.submit(GatherBoard.Nothing, linker.revision) { it == GatherBoard.Nothing })
    }

    @Test fun badInputLeavesSelectionAndRevisionIntact() {
        for (n in listOf(1, 5)) assertThrows(IllegalArgumentException::class.java) { LinkerState(n) }
        for (n in listOf(0, 3)) assertThrows(IllegalArgumentException::class.java) { LinkerState(2, n) }
        assertThrows(IllegalArgumentException::class.java) { ListLinker(columns + columns[0]) }
        val linker = ListLinker(columns)
        assertFalse(linker.tap(-1, 1))
        assertFalse(linker.tap(1, 3))
        assertFalse(linker.tieSelected(mapOf(0 to 0)))
        assertFalse(linker.tieSelected(mapOf(0 to 0, 1 to 5)))
        assertTrue(linker.tieSelected(mapOf(0 to 0, 2 to 1)))
        val revision = linker.revision
        assertFalse(linker.beginTie())
        assertFalse(linker.tieSelected(mapOf(0 to 2, 2 to 0)))
        assertFalse(linker.untie(2))
        assertSame(revision, linker.revision)
        assertEquals(GatherBoard.SetOf(setOf(0, 21)), linker.answer)
    }

    @Test fun refusalAllowsChangesButUncertainWriteAndDepartureCloseSubmission() {
        val linker = ListLinker(columns)
        assertTrue(linker.tieSelected(mapOf(0 to 0, 2 to 1)))
        val old = requireNotNull(linker.answer)
        assertFalse(linker.submit(old, linker.revision) { false })
        assertTrue(linker.tap(0, 1))
        assertFalse(linker.submit(old, linker.revision) { error("old selection") })
        val next = requireNotNull(linker.answer)
        assertThrows(IllegalStateException::class.java) {
            linker.submit(next, linker.revision) { error("unknown outcome") }
        }
        assertFalse(linker.tap(0, 2))
        assertFalse(linker.submit(next, linker.revision) { error("duplicate") })
        val fresh = ListLinker(columns, allowNone = true)
        val revision = fresh.revision
        fresh.depart()
        assertNotSame(revision, fresh.revision)
        assertFalse(fresh.submit(GatherBoard.Nothing, fresh.revision) { error("departed") })
    }

    @Test fun picturedRowsKeepSourceKeysEvenWhenUntimedOrLabelsRepeat() {
        val scan = PictureRows(listOf(PictureRows.Entry(4, 40, "same"), PictureRows.Entry(9, 90, "same")))
        val input = (columns + ListLinker.photograph("D", scan)).toMutableList()
        val linker = ListLinker(input)
        input.clear()
        assertTrue(linker.tap(3, 1))
        assertTrue(linker.tap(1, 0))
        assertEquals(GatherBoard.SetOf(setOf(10, 90)), linker.answer)
    }
}
