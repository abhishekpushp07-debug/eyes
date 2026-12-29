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
    private fun actions(row: DaySearch.Row<Pair<String, Long>>) = buildList {
        add(DayAction<Pair<String, Long>>("Open") { (context, seq) ->
            surface.open(context, seq)
            true
        })
        if (row === first) add(DayAction("Answer", answers::add))
        add(DayAction("Pin", pins::add))
    }
    private fun render(sections: List<CaseA11y.DaySection<Pair<String, Long>>>) =
        host.dayPanel(sections, 7, 2, ::actions)

    @Test fun lazyListPutsEachHeadingBeforeItsRowsAndSharesTheActualButtons() {
        lateinit var panel: NotebookPanel
        val page = NotebookDays(host, surface, filter, search, "Day only", { "Year $it" }, ::actions) { panel = it }
        filter.useAnyYear()
        page.select(7, 2)
        assertTrue(page.replace {
            hits + DaySearch.Hit(7, 2, null, first) + DaySearch.Hit(7, 2, 2019, second)
        })
        val shown = panel
        assertEquals(7, shown.size)
        val headings = listOf(0, 2, 5).map { shown[it] as NotebookPanel.Heading }
        assertEquals(listOf("Year 2019", "Year 2021", "Day only"), headings.map { it.text })
        assertTrue(headings.all { it.speak() })
        assertEquals(headings.map { it.text }, speech)
        val rows = listOf(1, 3, 4, 6).map { (shown[it] as NotebookPanel.Result).row }
        page.groups.flatMap { it.rows }.forEachIndexed { i, row -> assertSame(row, rows[i]) }
        assertTrue(rows[2].actions[1].perform())
        assertEquals(listOf(first.target), answers)
        assertEquals(0, panel.size)
        assertNotSame(shown, panel)
        assertNull(shown[4])
        assertFalse(headings.first().speak())
        assertFalse(rows.first().actions.first().perform())
        assertTrue(jumps.isEmpty())
    }

    @Test fun externalMinimizeSilencesACapturedHeadingEvenBeforePreviewReplacement() {
        lateinit var panel: NotebookPanel
        val reader = CaseA11y(ForensicsA11y(words, false, speech::add) { preview })
        val page = NotebookDays(reader, surface, filter, search, "Day only", { "Year $it" }, ::actions) { panel = it }
        filter.useAnyYear()
        page.select(7, 2)
        val old = panel
        val heading = old[0] as NotebookPanel.Heading
        surface.open("B", 3)
        assertNull(old[0])
        assertFalse(heading.speak())
        assertTrue(speech.isEmpty())
        preview = Any()
        page.restore()
        assertFalse(heading.speak())
        assertTrue((panel[0] as NotebookPanel.Heading).speak())
        assertEquals(listOf("Year 2021"), speech)
        assertEquals(listOf("B" to 3L), jumps)
    }

    @Test fun liveRollbackPublishesEmptyBeforeReadingAndRetiresDeferredPaints() {
        lateinit var panel: NotebookPanel
        val page = NotebookDays(host, surface, filter, search, "Day only", { "Year $it" }, ::actions) { panel = it }
        filter.useAnyYear()
        page.select(7, 2)
        val old = panel
        val heading = old[0] as NotebookPanel.Heading
        val pin = (old[1] as NotebookPanel.Result).row.actions.last()
        assertTrue(page.replace {
            assertNotSame(old, panel)
            assertEquals(0, panel.size)
            assertNull(old[1])
            assertFalse(heading.speak())
            assertFalse(pin.perform())
            emptyList()
        })
        assertNull(panel[0])
        assertTrue(page.groups.isEmpty())
        assertTrue(page.replace { hits })
        assertEquals(3, panel.size)
        assertNull(old[1])
        assertFalse(pin.perform())
        assertTrue(speech.isEmpty() && pins.isEmpty())
    }

    @Test fun nestedRefreshSurvivesARefusalAndAnOlderRevealRead() {
        lateinit var panel: NotebookPanel
        lateinit var page: NotebookDays<Pair<String, Long>>
        page = NotebookDays(host, surface, filter, search, "Day only", { "Year $it" }, {
            listOf(DayAction("Pin") {
                assertFalse(page.replace {
                    assertTrue(page.replace { listOf(DaySearch.Hit(7, 2, 2024, second)) })
                    hits
                })
                false
            })
        }) { panel = it }
        filter.useAnyYear()
        page.select(7, 2)
        val old = panel
        val pin = (old[1] as NotebookPanel.Result).row.actions.single()
        assertFalse(pin.perform())
        assertFalse(pin.perform())
        assertNull(old[0])
        assertEquals("Year 2024", (panel[0] as NotebookPanel.Heading).text)
        filter.useWindow(0)
        assertNull(panel[0])
        assertFalse(page.replace { error("window has no notebook refresh") })
    }

    @Test fun restoreRebindsOnlyTheCommittedWheelsToTheNewRevealedRows() {
        val page = NotebookDays(host, surface, filter, search, "Day only", { "Year $it" }, ::actions)
        filter.useAnyYear()
        page.select(7, 2)
        val before = page.groups.single()
        assertTrue(before.rows.first().actions.first().perform())
        assertTrue(page.groups.isEmpty())
        page.select(8, 2)
        assertTrue(search.replace {
            listOf(DaySearch.Hit(7, 2, 2022, first), DaySearch.Hit(8, 2, 2023, second))
        })
        preview = Any()
        page.restore()
        val after = page.groups.single()
        assertSame(search.displayed.single(), after.section.group)
        assertFalse(before.section.speakHeading())
        assertTrue(after.section.speakHeading())
        assertEquals(listOf("Year 2022"), speech)
        assertTrue(after.rows.single().actions.last().perform())
        assertEquals(listOf(second.target), jumps)
        assertEquals(listOf(first.target), pins)
        assertTrue(page.groups.isEmpty())
    }

    @Test fun restoringAfterEmptyRollbackRetiresBothViewsAndNeverReplaysTheJump() {
        val page = NotebookDays(host, surface, filter, search, "Day only", { "Year $it" }, ::actions)
        filter.useAnyYear()
        page.select(7, 2)
        val before = page.groups.single()
        assertTrue(before.rows.last().actions.first().perform())
        assertTrue(search.replace { emptyList() })
        preview = Any()
        page.restore()
        assertFalse(surface.minimized)
        assertTrue(page.groups.isEmpty())
        assertFalse(before.section.speakHeading())
        assertFalse(before.rows.last().actions.last().perform())
        assertEquals(listOf(first.target), jumps)
        assertTrue(pins.isEmpty() && speech.isEmpty())
    }

    @Test fun nestedSelectionOfSameDateWinsAndStopsFormattingRolledBackYears() {
        val formatted = mutableListOf<Int>()
        assertTrue(search.replace { hits + DaySearch.Hit(7, 2, 2025, first) })
        filter.useAnyYear()
        lateinit var page: NotebookDays<Pair<String, Long>>
        page = NotebookDays(host, surface, filter, search, "Day only", { year ->
            formatted.add(year)
            if (year == 2021) {
                assertTrue(search.replace { listOf(DaySearch.Hit(7, 2, null, first)) })
                page.select(7, 2)
            }
            "Year $year"
        }, ::actions)
        page.select(7, 2)
        assertEquals(listOf(2021), formatted)
        val fresh = page.groups.single()
        assertEquals("Day only", fresh.section.heading)
        assertTrue(search.replace {
            assertTrue(page.groups.isEmpty())
            emptyList()
        })
        assertTrue(page.groups.isEmpty())
        assertFalse(fresh.section.speakHeading())
        assertFalse(fresh.rows.single().actions.first().perform())
        assertTrue(jumps.isEmpty())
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
