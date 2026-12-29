package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.search.DaySearch
import studio.surfaces.search.DaySearch.Hit
import studio.surfaces.search.DaySearch.Row
import studio.surfaces.search.DaySearch.Source

/** Synthetic presentation state. Android capture and image comparison remain open. */
internal class DaySearchShotsTest {
    @Test fun unchangedRowsUnderThreeYearHeadingsAndOneDayOnlyHeading() {
        val years = listOf(2000, 2004, 2008, null)
        val rows = Source.entries.mapIndexed { i, source -> Row(source, "L$i", "  A…\n$i", i) }
        val hits = rows.mapIndexed { i, row -> Hit(29, years[i]?.let { 2 }, years[i], row) }
        val groups = DaySearch(hits.reversed()).groups(29, 2)
        assertEquals(years, groups.map { it.year })
        for ((i, group) in groups.withIndex()) assertSame(rows[i], group.rows.single())
    }
}
