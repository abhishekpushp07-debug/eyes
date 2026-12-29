package studio.surfaces

import androidx.compose.runtime.owner
import androidx.compose.runtime.release
import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.search.DaySearch
import studio.surfaces.search.SearchState
import studio.surfaces.search.SearchSurface
import studio.surfaces.search.SearchTimeFilter
import studio.surfaces.search.TimeSearch
import studio.ui.kit.components.column

internal class NotebookDayResultsTest {
    private val surface = SearchSurface<Int> { _, _ -> error("unexpected navigation") }
    private val search = DaySearch(listOf(2022, 2020, 2022, null).mapIndexed { index, year ->
        DaySearch.Hit(7, 2, year, DaySearch.Row(DaySearch.Source.PIN, "Pin", "Same", index))
    })
    private val filter = SearchTimeFilter(SearchState<TimeSearch<Int>, Int>(3), search, TimeSearch(1))
    private val words = ForensicsA11y.Lexicon(
        "From", "To", "Select", "Tie", "Untie", "Send", "Confirm", "Final",
        time = { error("time") }, summary = { _, _ -> error("tie") },
    )
    private var preview = Any()
    private val host = CaseA11y(ForensicsA11y(words, false, { error("duplicate speech") }) { preview })
    private val saved = mutableListOf<Int>()
    private val page = NotebookDays(host, surface, filter, search, "Day only", { "Year $it" }) {
        listOf(CaseA11y.DayAction("Save", saved::add))
    }

    private fun draw() {
        filter.useAnyYear()
        page.select(7, 2)
        NotebookDayResults(page)
        assertSame(page.panel, owner)
    }

    @Test fun nativeHeadingsAndIdenticalRowsKeepTheDisplayedOrderAndOriginalTargets() {
        draw()
        assertEquals(listOf("year", "field", "year", "field", "field", "year", "field"), column.types)
        column.types.indices.forEach(column.render)
        val field = listOf("label Pin", "body Same", "button Save")
        assertEquals(
            listOf("heading Year 2020") + field + "heading Year 2022" + field + field + "heading Day only" + field,
            column.labels,
        )
        column.clicks[1]()
        column.clicks[2]()
        assertEquals(listOf(2), saved)
        NotebookDayResults(page)
        assertTrue(column.types.isEmpty())
    }

    @Test fun latePaintAndDisposalCannotReadOrRetireAReplacementForTheSameDate() {
        draw()
        val old = column
        val dispose = release
        old.render(1)
        draw()
        dispose()
        old.render(0)
        old.render(3)
        old.clicks.single()()
        assertTrue(column.labels.isEmpty())
        assertTrue(saved.isEmpty())
        column.render(4)
        column.clicks.single()()
        assertEquals(listOf(0), saved)
    }

    @Test fun refusedPressOnAReplacedPreviewWithdrawsOnlyTheStalePanel() {
        draw()
        val first = page.panel
        column.render(1)
        preview = Any()
        column.clicks.single()()
        assertNotSame(first, page.panel)
        assertEquals(0, page.panel.size)
        assertTrue(saved.isEmpty())
    }

    @Test fun leavingWithdrawsBothInputsAndRestoreRequiresANewPress() {
        draw()
        column.render(1)
        val stale = column.clicks.single()
        release()
        stale()
        assertTrue(page.groups.isEmpty())
        assertEquals(0, page.panel.size)
        page.restore()
        NotebookDayResults(page)
        stale()
        assertTrue(saved.isEmpty())
        column.render(1)
        column.clicks.single()()
        assertEquals(listOf(1), saved)
    }
}
