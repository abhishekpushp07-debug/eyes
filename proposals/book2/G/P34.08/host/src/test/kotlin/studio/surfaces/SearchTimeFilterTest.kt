package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.engine.search.DateTokens
import studio.script.model.DateForms
import studio.surfaces.search.DaySearch
import studio.surfaces.search.Handle
import studio.surfaces.search.SearchState
import studio.surfaces.search.SearchSurface
import studio.surfaces.search.SearchTimeFilter
import studio.surfaces.search.TimeSearch
import studio.surfaces.search.replaceRevealed

internal class SearchTimeFilterTest {
    private val state = SearchState<TimeSearch<Int>, Int>(3)
    private val row = DaySearch.Row(DaySearch.Source.MESSAGE, "M", "29/2/2000", "A" to 7L)
    private val dates = DaySearch<Pair<String, Long>>(emptyList()).apply {
        replaceRevealed(DateTokens(DateForms(mapOf("M" to 2), listOf("/"), listOf("D")))) { listOf(row) }
    }
    private val day = TimeSearch(1)
    private val panel = SearchTimeFilter(state, dates, day)

    @Test fun roundTripKeepsTheRevealedWindowAndRetiresDateActions() {
        val current = day.selectDay(2, setOf(1, 2)).moved(Handle.START, 120).moved(Handle.END, 135)
        panel.useWindow(0, current)
        panel.useAnyYear()
        assertNull(panel.window)
        assertNull(state.takeDue(80))
        val group = panel.selectDate(29, 2).single()
        val jumps = mutableListOf<Pair<String, Long>>()
        val surface = SearchSurface<String> { context, seq -> jumps.add(context to seq) }
        fun open() = dates.route(29, 2, group, row) { (context, seq) ->
            surface.open(context, seq)
            true
        }
        assertTrue(open())
        assertTrue(surface.minimized)
        surface.restore()
        panel.useWindow(100)
        assertSame(current, panel.window)
        assertTrue(dates.displayed.isEmpty())
        assertTrue(panel.selectDate(29, 2).isEmpty())
        assertFalse(open())
        assertNull(state.takeDue(179))
        assertSame(current, state.takeDue(180)!!.filters)
        panel.useAnyYear()
        assertNotSame(group, panel.selectDate(29, 2).single())
        assertFalse(open())
        assertEquals(listOf(row.target), jumps)
    }

    @Test fun switchingDuringWindowCompletionRetiresItsRowsAndPreservesRecentsUntilReset() {
        state.change("q", day, 0)
        assertTrue(state.complete(state.takeDue(80)!!, listOf(1)))
        panel.useWindow(100)
        val request = state.takeDue(180)!!
        val late = object : AbstractList<Int>() {
            override val size = 1
            override fun get(index: Int): Int {
                panel.useAnyYear()
                panel.selectDate(29, 2)
                return 2
            }
        }
        assertFalse(state.complete(request, late))
        assertTrue(state.results.isEmpty())
        assertEquals(listOf("q"), state.recent)
        val group = dates.displayed.single()
        panel.reset(day)
        assertTrue(state.recent.isEmpty())
        assertTrue(dates.months.isEmpty())
        assertFalse(dates.route(29, 2, group, row) { error("old slot") })
        panel.useAnyYear()
        assertTrue(panel.selectDate(29, 2).isEmpty())
    }
}
