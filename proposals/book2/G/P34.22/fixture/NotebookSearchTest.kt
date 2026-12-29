package studio.surfaces

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.release
import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.search.*
import studio.ui.kit.components.column
import studio.ui.kit.components.controls

internal class NotebookSearchTest {
    private val page = SearchResults()
    private val input = TextFieldState()
    private val opened = mutableListOf<Long>()
    private val pins = mutableListOf<Long>()
    private val surface = SearchSurface<Int> { _, seq -> opened.add(seq) }
    private val hits = listOf(2021, null, 2019, 2020).mapIndexed { index, year ->
        val row = DaySearch.Row(DaySearch.Source.MESSAGE, "Message", "Same", index.toLong())
        DaySearch.Hit(9, 4, year, row)
    }
    private val search = DaySearch(hits)
    private val state = SearchState<TimeSearch<Int>, Int>(3)
    private val filter = SearchTimeFilter(state, search, TimeSearch(1))
    private val words = ForensicsA11y.Lexicon(
        "From", "To", "Select", "Tie", "Untie", "Send", "Confirm", "Final",
        time = { error("time") }, summary = { _, _ -> error("tie") },
    )
    private val host = CaseA11y(ForensicsA11y(words, false, { error("duplicate speech") }) { page.frames.value })
    private val days = NotebookDays(host, surface, filter, search, "Day only", Int::toString) {
        listOf(
            CaseA11y.DayAction("Open") { seq ->
                surface.open(1, seq)
                true
            },
            CaseA11y.DayAction("Pin", pins::add),
        )
    }
    private var draws = 0
    private lateinit var choices: (Int) -> List<Int>
    private lateinit var select: (Int, Int) -> Unit
    private lateinit var leave: (Long) -> Unit

    private fun render() {
        controls.clear()
        ConversationSearch(page, SearchScope(), SearchActions(), input, days) { months, daysIn, pick, window ->
            draws++
            assertEquals(search.months, months)
            choices = daysIn
            select = pick
            leave = window
        }
    }

    private fun enter() {
        page.useAnyYear(days)
        render()
        assertEquals(listOf(9), choices(4))
        assertTrue(choices(5).isEmpty())
        select(9, 4)
        render()
    }

    @Test fun onlyTheActiveSlotRunsAndBothPendingSearchesRetire() {
        render()
        assertEquals(1, page.ordinary)
        page.change("fixture", SearchScope(), 0)
        val running = page.queries.takeDue(80)!!
        filter.useWindow(0)
        enter()
        assertFalse(page.queries.complete(running, listOf(1)))
        assertNull(state.takeDue(80))
        assertEquals(1, page.ordinary)
        assertEquals(2, draws)
        column.types.indices.forEach(column.render)
        val field = listOf("label Message", "body Same", "button Open", "button Pin")
        val expected = listOf("2019", "2020", "2021", "Day only").flatMap { listOf("heading $it") + field }
        assertEquals(expected, column.labels)
        val old = column
        leave(100)
        render()
        assertEquals(2, page.ordinary)
        assertEquals(TimeSearch(1), state.takeDue(180)!!.filters)
        old.clicks[1]()
        assertTrue(pins.isEmpty())
    }

    @Test fun minimizeAndRestoreRetireControlsAndEachOpenRequiresANewPress() {
        enter()
        column.render(1)
        val open = column.clicks.first()
        val prior = select
        controls.single().second()
        open()
        prior(2, 4)
        render()
        assertEquals("Restore", controls.single().first)
        assertEquals(2, draws)
        controls.single().second()
        render()
        assertEquals("Minimize", controls.single().first)
        column.render(1)
        column.clicks.first()()
        render()
        assertEquals("Restore", controls.single().first)
        assertEquals(listOf(2L), opened)
        controls.single().second()
        render()
        open()
        column.render(3)
        column.clicks.last()()
        assertEquals(listOf(2L), opened)
        assertEquals(listOf(3L), pins)
    }

    @Test fun latePaintAndWheelPressCannotFollowAFrameOrARevealedFieldReplacement() {
        enter()
        val old = column
        val dispose = release
        old.render(1)
        page.frames.value = Any()
        render()
        assertTrue(controls.isEmpty())
        assertEquals(2, draws)
        assertEquals(0, days.panel.size)
        old.render(2)
        old.clicks.first()()
        assertEquals(4, old.labels.size)
        assertTrue(choices(4).isEmpty())
        assertTrue(days.replace { hits.take(1) })
        select(1, 1)
        leave(5)
        dispose()
        render()
        assertEquals(listOf("year", "field"), column.types)
        column.render(1)
        column.clicks.last()()
        assertEquals(listOf(0L), pins)
        assertTrue(opened.isEmpty())
    }

    @Test fun historyAndClosedScreensNeverAcquireAResultSlot() {
        page.reading = Any()
        page.useAnyYear(days)
        assertFalse(days.anyYear)
        page.reading = null
        enter()
        page.reading = Any()
        render()
        assertEquals(1, page.ordinary)
        page.reading = null
        page.closed = true
        render()
        assertTrue(controls.isEmpty())
        assertEquals(2, draws)
        assertEquals(1, page.ordinary)
        column.render(1)
        assertTrue(column.labels.isEmpty())
    }
}
