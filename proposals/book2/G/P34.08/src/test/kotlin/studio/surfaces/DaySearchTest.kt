package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.search.DaySearch
import studio.surfaces.search.DaySearch.Hit
import studio.surfaces.search.DaySearch.Row
import studio.surfaces.search.DaySearch.Source

internal class DaySearchTest {
    private fun row(id: Int) = Row(Source.MESSAGE, "M", "  X…\n", id)
    private val leap = Hit(29, 2, 2020, row(1))

    @Test fun threeYearsAscendingAndReversePostingOrderWithinAYear() {
        val hits = listOf(leap, Hit(29, 2, 2016, row(2)), Hit(29, 2, 2024, row(3)), Hit(29, 2, 2016, row(4)))
        val groups = DaySearch(hits).groups(29, 2)
        assertEquals(listOf(2016, 2020, 2024), groups.map { it.year })
        assertEquals(listOf(listOf(4, 2), listOf(1), listOf(3)), groups.map { it.rows.map { row -> row.target } })
    }

    @Test fun wheelsUseOnlyRevealedPairsAndTrackRestore() {
        val visible = mutableListOf(leap, Hit(5, 9, null, row(2)), Hit(3, 9, null, row(3)), Hit(8, null, null, row(4)))
        val before = DaySearch(visible)
        visible.add(Hit(8, 7, 2000, row(5)))
        val after = DaySearch(visible)
        visible.clear()
        assertEquals(listOf(2, 9), before.months)
        assertEquals(listOf(29), before.days(2))
        assertEquals(listOf(3, 5), before.days(9))
        assertTrue(before.days(7).isEmpty())
        assertTrue(before.groups(8, 7).isEmpty())
        assertTrue(before.groups(8, 2).isEmpty())
        assertTrue(before.groups(5, 2).isEmpty())
        assertEquals(listOf(2, 7, 9), after.months)
        assertEquals(listOf(8), after.days(7))
        assertTrue(DaySearch(visible).months.isEmpty())
    }

    @Test fun bareDaysFollowYearlessRowsAndNeverRepeatAnExactLocation() {
        val hits = listOf(
            leap, Hit(29, null, null, leap.row), Hit(29, 2, null, row(2)),
            Hit(29, null, null, row(3)), Hit(29, null, null, row(2)), Hit(29, 3, null, row(4)),
        )
        val search = DaySearch(hits)
        val feb = search.groups(29, 2)
        assertEquals(listOf(2020, null), feb.map { it.year })
        assertEquals(listOf(2, 3), feb.last().rows.map { it.target })
        assertEquals(listOf(4, 2, 3, 1), search.groups(29, 3).single().rows.map { it.target })
    }

    @Test fun actionsReuseEachShownTargetAndRejectForeignOrWithdrawnRows() {
        val search = DaySearch(listOf(leap))
        val group = search.groups(29, 2).single()
        val shown = group.rows.single()
        assertSame(leap.row, shown)
        val actions = mutableListOf<Int>()
        assertTrue(search.route(29, 2, group, shown, actions::add))
        assertFalse(search.route(29, 2, group, shown) { actions.add(it) && false })
        assertFalse(search.route(29, 2, group, row(1), actions::add))
        assertFalse(search.route(29, 3, group, shown, actions::add))
        assertFalse(DaySearch<Int>(emptyList()).route(29, 2, group, shown, actions::add))
        assertEquals(listOf(1, 1), actions)
    }

    @Test fun aSharedFieldCannotCarryAnActionAcrossWheelChangesOrRollback() {
        val hits = listOf(leap, Hit(29, 3, 2020, leap.row))
        val search = DaySearch(hits)
        val feb = search.groups(29, 2).single()
        assertSame(feb, search.groups(29, 2).single())
        val march = search.groups(29, 3).single()
        assertFalse(search.route(29, 3, feb, leap.row) { error("old pair") })
        assertTrue(search.route(29, 3, march, leap.row) { it == 1 })
        val back = search.groups(29, 2).single()
        assertFalse(search.route(29, 2, feb, leap.row) { error("old visit") })
        val restored = DaySearch(hits)
        val current = restored.groups(29, 2).single()
        assertFalse(restored.route(29, 2, back, leap.row) { error("old index") })
        assertTrue(restored.route(29, 2, current, leap.row) { it == 1 })
    }

    @Test fun malformedProjectionCannotCreateWheels() {
        for ((day, month, year) in listOf(
            Triple(29, 2, 2019), Triple(31, 4, null), Triple(2, 0, null),
            Triple(0, null, null), Triple(1, null, 2000), Triple(1, 2, 0),
        )) assertThrows(IllegalArgumentException::class.java) { Hit(day, month, year, row(1)) }
        assertThrows(IllegalArgumentException::class.java) { Row(Source.INFO, " ", "X", 1) }
    }
}
