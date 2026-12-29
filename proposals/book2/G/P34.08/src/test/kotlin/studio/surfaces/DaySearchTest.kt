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

    @Test fun aWindowChangeRetiresRowsWithoutLosingTheAnyYearWheels() {
        val search = DaySearch(listOf(leap))
        val first = search.groups(29, 2).single()
        search.useWindow()
        assertTrue(search.displayed.isEmpty())
        assertFalse(search.route(29, 2, first, leap.row) { error("window") })
        assertEquals(listOf(2), search.months)
        assertEquals(listOf(29), search.days(2))
        val restored = search.groups(29, 2).single()
        assertFalse(search.route(29, 2, first, leap.row) { error("old date panel") })
        assertTrue(search.route(29, 2, restored, leap.row) { it == 1 })
    }

    @Test fun switchingSlotsDuringLocationComparisonCannotRepublishTheOldGroups() {
        val search = DaySearch<Any>(emptyList())
        val newRow = Row<Any>(Source.PIN, "P", "3/9", 2)
        val target = object {
            override fun hashCode(): Int {
                assertTrue(search.replace { listOf(Hit(3, 9, null, newRow)) })
                search.groups(3, 9)
                return 1
            }
        }
        val old = Row<Any>(Source.PAPER_LINE, "L", "29/2", target)
        assertTrue(search.replace { listOf(Hit(29, 2, null, old)) })
        assertTrue(search.groups(29, 2).isEmpty())
        assertEquals(listOf(9), search.months)
        assertSame(newRow, search.displayed.single().rows.single())
    }

    @Test fun restoreWithdrawsActionsBeforeReadingAndRebuildsEvenAnEqualProjection() {
        val hidden = Hit(3, 9, null, row(2))
        val search = DaySearch(listOf(leap, hidden))
        val old = search.groups(29, 2).single()
        assertSame(old, search.displayed.single())
        assertTrue(search.replace {
            assertTrue(search.displayed.isEmpty())
            assertTrue(search.months.isEmpty())
            assertTrue(search.days(2).isEmpty())
            assertTrue(search.groups(29, 2).isEmpty())
            assertFalse(search.route(29, 2, old, leap.row) { error("during restore") })
            listOf(leap)
        })
        assertEquals(listOf(2), search.months)
        assertTrue(search.groups(3, 9).isEmpty())
        val first = search.groups(29, 2).single()
        assertFalse(search.route(29, 2, old, leap.row) { error("withdrawn") })
        assertTrue(search.replace { listOf(leap) })
        val fresh = search.groups(29, 2).single()
        assertFalse(search.route(29, 2, first, leap.row) { error("old projection") })
        assertTrue(search.route(29, 2, fresh, leap.row) { it == 1 })
    }

    @Test fun aSlotSwitchDuringDeferredMaterializationWinsOverTheOlderRead() {
        val search = DaySearch(listOf(leap))
        val current = Hit(3, 9, null, row(2))
        val deferred = object : AbstractList<Hit<Int>>() {
            override val size = 1
            override fun get(index: Int): Hit<Int> {
                assertTrue(search.replace { listOf(current) })
                search.groups(3, 9)
                return leap
            }
        }
        assertFalse(search.replace { deferred })
        assertEquals(listOf(9), search.months)
        assertTrue(search.days(2).isEmpty())
        assertSame(current.row, search.groups(3, 9).single().rows.single())
    }

    @Test fun failedReadKeepsOldWheelsAndActionsRetiredUntilAnotherRestore() {
        val search = DaySearch(listOf(leap))
        val old = search.groups(29, 2).single()
        assertThrows(IllegalStateException::class.java) { search.replace { error("read failed") } }
        assertTrue(search.months.isEmpty())
        assertTrue(search.groups(29, 2).isEmpty())
        assertFalse(search.route(29, 2, old, leap.row) { error("stale") })
        assertTrue(search.replace { listOf(leap) })
        assertSame(leap.row, search.groups(29, 2).single().rows.single())
    }

    @Test fun malformedProjectionCannotCreateWheels() {
        for ((day, month, year) in listOf(
            Triple(29, 2, 2019), Triple(31, 4, null), Triple(2, 0, null),
            Triple(0, null, null), Triple(1, null, 2000), Triple(1, 2, 0),
        )) assertThrows(IllegalArgumentException::class.java) { Hit(day, month, year, row(1)) }
        assertThrows(IllegalArgumentException::class.java) { Row(Source.INFO, " ", "X", 1) }
    }
}
