package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.CaseA11y.DayAction
import studio.surfaces.search.DaySearch
import studio.surfaces.search.SearchState
import studio.surfaces.search.SearchSurface
import studio.surfaces.search.SearchTimeFilter
import studio.surfaces.search.TimeSearch

internal class DayPanelTest {
    private val first = DaySearch.Row(DaySearch.Source.PIN, "Source", "Same", "A" to 1L)
    private val second = DaySearch.Row(DaySearch.Source.PIN, "Source", "Same", "A" to 2L)
    private val hits = listOf(first, second).map { DaySearch.Hit(7, 2, 2021, it) }
    private val search = DaySearch(hits)
    private val filter = SearchTimeFilter(SearchState<TimeSearch<Int>, Int>(3), search, TimeSearch(1))
    private val speech = mutableListOf<String>()
    private val jumps = mutableListOf<Pair<String, Long>>()
    private val pins = mutableListOf<Pair<String, Long>>()
    private val answers = mutableListOf<Pair<String, Long>>()
    private val surface = SearchSurface<String> { context, seq -> jumps.add(context to seq) }
    private val words = ForensicsA11y.Lexicon(
        "From", "To", "Select", "Tie", "Untie", "Send", "Confirm", "Final",
        time = { error("time") }, summary = { _, _ -> error("tie") },
    )
    private var preview = Any()
    private val host = CaseA11y(ForensicsA11y(words, false, speech::add) {
        if (surface.minimized) null else preview
    })

    private fun commit() = host.daySearch(search, "Day only") { "Year $it" }
    private fun render(sections: List<CaseA11y.DaySection<Pair<String, Long>>>) =
        host.dayPanel(sections, 7, 2) { row ->
            buildList {
                add(DayAction("Open") { (context, seq) ->
                    surface.open(context, seq)
                    true
                })
                if (row === first) add(DayAction("Answer", answers::add))
                add(DayAction("Pin", pins::add))
            }
        }

    @Test fun wheelRowsShareTheHeadingLabelsAndExactOpenAnswerAndPinActions() {
        filter.useAnyYear()
        val shown = filter.selectDate(7, 2).single()
        val page = render(commit()).single()
        assertSame(shown, page.section.group)
        assertTrue(page.section.speakHeading())
        assertEquals(listOf("Year 2021"), speech)
        assertEquals(shown.rows.map { it.label to it.text }, page.rows.map { it.label to it.value })
        assertEquals(listOf("Open", "Pin"), page.rows.first().actions.map { it.label })
        assertEquals(listOf("Open", "Answer", "Pin"), page.rows.last().actions.map { it.label })
        assertTrue(page.rows.first().actions.first().perform())
        assertTrue(surface.minimized)
        assertFalse(page.rows.last().actions.last().perform())
        assertTrue(render(commit()).isEmpty())
        surface.restore()
        preview = Any()
        val restored = render(commit()).single()
        assertTrue(restored.rows.last().actions[1].perform())
        assertFalse(restored.section.speakHeading())
        assertTrue(render(commit()).single().rows.first().actions.last().perform())
        assertEquals(listOf(second.target), jumps)
        assertEquals(listOf(first.target), answers)
        assertEquals(listOf(second.target), pins)
    }

    @Test fun lateRenderCannotRebindAReplacedPreviewOrCancelItsSuccessor() {
        filter.useAnyYear()
        filter.selectDate(7, 2)
        val old = commit()
        val stale = render(old).single()
        preview = Any()
        val fresh = render(commit()).single()
        assertSame(stale.section.group, fresh.section.group)
        assertTrue(render(old).isEmpty())
        assertFalse(stale.rows.first().actions.first().perform())
        assertTrue(fresh.section.speakHeading())
        filter.useWindow(0)
        assertFalse(fresh.rows.first().actions.last().perform())
        assertFalse(fresh.section.speakHeading())
        assertTrue(jumps.isEmpty() && pins.isEmpty())
    }
}
