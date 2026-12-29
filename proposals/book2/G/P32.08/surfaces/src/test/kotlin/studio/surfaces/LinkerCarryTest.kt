package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.cross.GatherBoard
import studio.surfaces.lists.LinkerCarry
import studio.surfaces.lists.ListLinker.Column
import studio.surfaces.lists.ListLinker.Row

internal class LinkerCarryTest {
    private val columns = List(3) { c -> Column("C$c", List(3) { r -> Row(10 * c + r, "same") }) }
    private val earlier = setOf(21, 0, 12)

    @Test fun earlierTieIsLockedAndOnlyANewTieCanSubmit() {
        val carry = requireNotNull(LinkerCarry.open(columns, earlier, true))
        val board = carry.linker
        assertEquals(mapOf(0 to 0, 1 to 2, 2 to 1), carry.locked)
        assertFalse(carry.tap(2, 1))
        assertFalse(board.untie(0))
        assertTrue(carry.tap(2, 0))
        assertNull(board.answer)
        assertTrue(carry.tap(0, 1))
        val sent = mutableListOf<GatherBoard.Answer<Int>>()
        assertTrue(carry.submit(requireNotNull(board.answer), board.revision, sent::add))
        assertEquals(listOf(GatherBoard.SetOf(setOf(1, 20))), sent)
        assertEquals(3, carry.locked.size)
    }

    @Test fun explicitNoneNeverIncludesThePreviousTie() {
        val carry = requireNotNull(LinkerCarry.open(columns, earlier, true))
        val board = carry.linker
        assertTrue(board.ties.isEmpty())
        assertTrue(carry.submit(requireNotNull(board.answer), board.revision) { it === GatherBoard.Nothing })
        assertNull(requireNotNull(LinkerCarry.open(columns, earlier, false)).linker.answer)
    }

    @Test fun resolvedKeysSurviveRowReorderingAndListOnlyCarriesNoRows() {
        val reversed = columns.map { Column(it.heading, it.rows.reversed()) }
        val carry = requireNotNull(LinkerCarry.open(reversed, earlier, true))
        assertEquals(mapOf(0 to 2, 1 to 0, 2 to 1), carry.locked)
        for (option in listOf(null, emptySet<Int>())) {
            assertTrue(requireNotNull(LinkerCarry.open(columns, option, true)).locked.isEmpty())
        }
    }

    @Test fun absentAmbiguousAndReusedRowsNeverSend() {
        assertNull(LinkerCarry.open(columns, setOf(0, 90), true))
        assertNull(LinkerCarry.open(columns, setOf(0, 1), true))
        assertNull(LinkerCarry.open(columns + columns.first(), earlier, true))
        val carry = requireNotNull(LinkerCarry.open(columns, earlier, true))
        val board = carry.linker
        assertTrue(board.tieSelected(mapOf(0 to 0, 1 to 1)))
        assertFalse(carry.submit(requireNotNull(board.answer), board.revision) { error("locked row") })
    }
}
