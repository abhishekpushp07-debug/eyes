package studio.surfaces

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.effects
import androidx.compose.runtime.release
import androidx.compose.runtime.wheelKeys
import androidx.compose.ui.viewinterop.wheels
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import studio.engine.session.SessionState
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
    private val reads = mutableListOf<SessionState>()
    private var revealed: () -> List<DaySearch.Hit<Long>> = { hits }
    private lateinit var choices: (Int) -> List<Int>
    private lateinit var select: (Int, Int) -> Unit
    private lateinit var leave: (Long) -> Unit

    private fun read(frame: SessionState): NotebookFields<Long> {
        assertSame(page.frames.value, frame)
        assertTrue(page.visible(frame))
        assertNull(page.reading)
        assertTrue(days.months.isEmpty())
        assertEquals(0, days.panel.size)
        reads.add(frame)
        return NotebookFields(revealed())
    }

    private fun chip() = page.anyYearChip("Any year", days)

    private fun render(commit: Boolean = true) {
        check(effects.isEmpty())
        controls.clear()
        ConversationSearch(page, SearchScope(), SearchActions(), input, days, ::read) { months, daysIn, pick, window ->
            draws++
            assertEquals(search.months, months)
            choices = daysIn
            select = pick
            leave = window
        }
        if (commit && effects.isNotEmpty()) effects.removeAt(0)()
    }

    private fun enter() {
        chip().open()
        render()
        assertTrue(controls.isEmpty())
        render()
        assertEquals(listOf(9), choices(4))
        assertTrue(choices(5).isEmpty())
        select(9, 4)
        render()
    }

    @Test fun wheelPermissionCannotOverrideANewerSelection() = replaceDuringPick(1, true)

    @Test fun initialSelectionPermissionCannotOverrideANewerSelection() = replaceDuringPick(2, true)

    @Test fun approvalAfterGroupingCannotSilenceANewerSelection() = replaceDuringPick(3, true)

    @Test fun refusalAfterGroupingCannotWithdrawANewerSelection() = replaceDuringPick(3, false)

    @Test fun selectingTheSameDateAgainKeepsTheNewPanel() = reenterSameDate(false)

    @Test fun disposalDuringPermissionLeavesTheHostSilent() = reenterSameDate(true)

    private fun reenterSameDate(dispose: Boolean) = runBlocking {
        var armed = false
        lateinit var replacement: NotebookPanel
        chip().open()
        days.sync(page, page.frames.value, days.panel) {
            NotebookFields(hits) {
                if (armed) {
                    armed = false
                    if (dispose) days.withdraw(days.panel) else days.select(9, 4)
                    replacement = days.panel
                }
                true
            }
        }
        days.select(9, 4)
        val original = days.panel
        val pin = (original[1] as NotebookPanel.Result).row.actions.last()
        armed = true
        days.select(9, 4)
        assertNotSame(original, replacement)
        assertSame(replacement, days.panel)
        assertNull(original[0])
        assertEquals(if (dispose) 0 else 8, days.panel.size)
        assertFalse(pin.perform())
        assertTrue(pins.isEmpty())
    }

    private fun replaceDuringPick(grantNumber: Int, allow: Boolean) = runBlocking {
        var remaining = 0
        lateinit var november: NotebookPanel
        chip().open()
        days.sync(page, page.frames.value, days.panel) {
            NotebookFields(hits + DaySearch.Hit(9, 11, 2025, hits.first().row)) {
                if (remaining > 0 && --remaining == 0) {
                    days.select(9, 11)
                    november = days.panel
                    allow
                } else true
            }
        }
        days.select(0, 4)
        native()
        val april = wheels.last()
        val disposeApril = release
        remaining = grantNumber // Host callback, before assigning wheels, then after grouping.
        april.change(1)
        assertEquals(0, remaining)
        assertEquals(9 to 11, days.selection)
        assertSame(november, days.panel)
        native()
        disposeApril()
        april.change(0)
        assertEquals(listOf(2, 1), wheels.map { it.value })
        assertEquals(listOf("year", "field"), column.types)
        column.render(0)
        assertEquals(listOf("heading 2025"), column.labels)
        assertTrue(pins.isEmpty() && opened.isEmpty())
        column.render(1)
        column.clicks.last()()
        assertEquals(listOf(0L), pins)
    }

    @Test fun lastPinCheckCannotFollowADateReplacementOrTheSameDateBack() = runBlocking {
        var checks = 0
        chip().open()
        days.sync(page, page.frames.value, days.panel) {
            NotebookFields(hits + DaySearch.Hit(9, 11, 2025, hits.first().row)) {
                if (checks > 0 && --checks == 0) days.select(9, 11)
                true
            }
        }
        days.select(9, 4)
        render()
        val april = column
        val disposeApril = release
        april.render(1)
        checks = 4 // Host, before and after preview lookup, then the final Pin permission.
        april.clicks.last()()
        assertEquals(0, checks)
        assertTrue(pins.isEmpty())
        render()
        disposeApril()
        column.render(0)
        assertEquals(listOf("heading 2025"), column.labels)
        select(9, 4)
        render()
        april.render(0)
        april.clicks.last()()
        assertEquals(4, april.labels.size)
        assertTrue(pins.isEmpty())
        column.render(0)
        assertEquals(listOf("heading 2019"), column.labels)
        column.render(1)
        column.clicks.last()()
        assertEquals(listOf(2L), pins)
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
        page.frames.value = SessionState()
        revealed = { hits.take(1) }
        render(commit = false)
        assertTrue(controls.isEmpty())
        assertEquals(2, draws)
        assertEquals(0, days.panel.size)
        old.render(2)
        old.clicks.first()()
        assertEquals(4, old.labels.size)
        assertTrue(choices(4).isEmpty())
        effects.removeAt(0)()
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
        chip().open()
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
        assertEquals(1, reads.size)
    }

    @Test fun oldChipsAndEffectsCannotReenterAfterAFrameOrModeChange() {
        val old = chip()
        assertEquals("Any year", old.label)
        assertFalse(old.selected)
        page.frames.value = SessionState()
        old.open()
        assertFalse(days.anyYear)
        val current = chip()
        current.open()
        render(commit = false)
        val delayed = effects.removeAt(0)
        page.frames.value = SessionState()
        delayed()
        assertTrue(reads.isEmpty())
        render()
        render(commit = false)
        leave(20)
        current.open()
        effects.removeAt(0)()
        render()
        assertFalse(days.anyYear)
        assertEquals(1, page.ordinary)
        assertEquals(listOf(page.frames.value), reads)
    }

    @Test fun minimizedVisitRefreshesWithoutPublishingUntilRestored() {
        enter()
        val original = page.frames.value
        controls.single().second()
        page.frames.value = SessionState()
        revealed = { hits.take(1) }
        render()
        assertEquals(0, days.panel.size)
        render()
        assertEquals("Restore", controls.single().first)
        controls.single().second()
        render()
        assertEquals(listOf("year", "field"), column.types)
        column.render(0)
        assertEquals(listOf("heading 2021"), column.labels)
        assertEquals(listOf(original, page.frames.value), reads)
        assertTrue(opened.isEmpty() && pins.isEmpty())
    }

    @Test fun hiddenFrameAndHistoryRetireWheelsEvenWhenTheSameFrameReturns() {
        enter()
        val original = page.frames.value
        val earlier = choices
        page.frames.value = SessionState(playing = false)
        render()
        assertTrue(search.months.isEmpty())
        page.frames.value = original
        revealed = { emptyList() }
        render()
        render()
        assertTrue(column.types.isEmpty())
        assertTrue(choices(4).isEmpty())
        page.reading = Any()
        render()
        page.reading = null
        revealed = { hits.take(1) }
        render()
        render()
        assertEquals(listOf("year", "field"), column.types)
        assertEquals(List(3) { original }, reads)
        assertTrue(earlier(4).isEmpty())
    }

    @Test fun frameChangedInsideReadCannotInstallItsWheelsOrHeadings() {
        enter()
        page.frames.value = SessionState()
        revealed = {
            page.frames.value = SessionState()
            hits
        }
        render()
        assertTrue(search.months.isEmpty())
        assertTrue(search.displayed.isEmpty())
        revealed = { hits.takeLast(1) }
        render()
        render()
        column.render(0)
        assertEquals(listOf("heading 2020"), column.labels)
        assertEquals(3, reads.size)
    }

    private fun native(monthLabel: String = "Month", dayLabel: String = "Day") {
        wheels.clear()
        wheelKeys.clear()
        controls.clear()
        val labels = NotebookDateLabels(
            "Any year", "Window", { "$monthLabel ${it ?: "?"}" }, { "$dayLabel ${it ?: "?"}" },
        )
        NotebookSearch(page, SearchScope(), ::SearchActions, input, days, ::read, labels) { 100L }
        if (effects.isNotEmpty()) effects.removeAt(0)()
    }

    private fun mount() {
        native()
        assertEquals("Any year", page.chip!!.label)
        page.chip!!.open()
        native()
        assertTrue(wheels.isEmpty())
        native()
        assertEquals(listOf("Minimize", "Window"), controls.map { it.first })
    }

    @Test fun nativeWheelsOfferSparseRevealedPairsAndOnlyTheSelectedDateGetsHeadings() {
        revealed = { hits + DaySearch.Hit(23, 4, 2024, hits.first().row) + DaySearch.Hit(6, 11, 2025, hits.last().row) }
        mount()
        assertEquals(listOf("Month ?", "Month 4", "Month 11"), wheels.first().displayedValues.toList())
        assertFalse(wheels.last().isEnabled)
        wheels.first().change(1)
        native()
        assertTrue(column.types.isEmpty())
        assertEquals(listOf("Day ?", "Day 9", "Day 23"), wheels.last().displayedValues.toList())
        wheels.last().change(2)
        native()
        assertEquals(listOf(1, 2), wheels.map { it.value })
        column.types.indices.forEach(column.render)
        assertEquals(listOf("heading 2024"), column.labels.filter { it.startsWith("heading") })
        val oldDay = wheels.last()
        wheels.first().change(2)
        native()
        oldDay.change(1)
        assertTrue(column.types.isEmpty())
        assertEquals(listOf(2, 0), wheels.map { it.value })
        assertEquals(listOf("Day ?", "Day 6"), wheels.last().displayedValues.toList())
        wheels.last().change(1)
        native()
        column.render(0)
        assertEquals(listOf("heading 2025"), column.labels)
        controls.last().second()
        native()
        assertTrue(wheels.isEmpty())
        assertEquals(TimeSearch(1), state.takeDue(180)!!.filters)
    }

    @Test fun nativeMonthKeepsOnlyAStillAvailableDayAndPromptClearsResults() {
        revealed = { hits + DaySearch.Hit(9, 11, 2025, hits.first().row) }
        mount()
        wheels.first().change(1)
        native()
        wheels.last().change(1)
        native()
        wheels.first().change(2)
        native()
        assertEquals(listOf(2, 1), wheels.map { it.value })
        column.render(0)
        assertEquals(listOf("heading 2025"), column.labels)
        wheels.last().change(0)
        native()
        assertTrue(column.types.isEmpty())
        wheels.first().change(0)
        native()
        assertEquals(listOf(0, 0), wheels.map { it.value })
        assertFalse(wheels.last().isEnabled)
    }

    @Test fun nativeWheelIdentityChangesForANewMonthWithTheSameDaysAndForTranslatedLabels() {
        revealed = { hits + DaySearch.Hit(9, 11, 2025, hits.first().row) }
        mount()
        wheels.first().change(1)
        native()
        val april = wheelKeys.toList()
        val oldDay = wheels.last()
        wheels.first().change(2)
        native()
        val november = wheelKeys.toList()
        assertEquals(april.first(), november.first())
        assertNotEquals(april.last(), november.last())
        oldDay.change(1)
        native("M", "D")
        assertNotEquals(november.first(), wheelKeys.first())
        assertNotEquals(november.last(), wheelKeys.last())
        assertEquals(listOf("D ?", "D 9"), wheels.last().displayedValues.toList())
        assertTrue(column.types.isEmpty())
    }

    @Test fun nativeWheelCallbacksCannotSurviveRollbackOrRestore() {
        mount()
        wheels.first().change(1)
        native()
        wheels.last().change(1)
        native()
        val old = wheels.first()
        controls.first().second()
        native()
        assertTrue(wheels.isEmpty())
        controls.single().second()
        native()
        old.change(0)
        native()
        assertEquals(listOf(1, 1), wheels.map { it.value })
        val restored = wheels.last()
        page.frames.value = SessionState()
        revealed = { emptyList() }
        restored.change(0)
        native()
        assertTrue(wheels.isEmpty())
        native()
        assertTrue(wheels.none { it.isEnabled })
        assertEquals(listOf("Month ?", "Day ?"), wheels.map { it.displayedValues.single() })
        assertTrue(column.types.isEmpty())
        assertTrue(pins.isEmpty() && opened.isEmpty())
    }

    @Test fun aSuspendedReadCannotInstallAfterCancellationOrReplaceANewVisitOnTheSameFrame() = runBlocking {
        enter()
        val old = column
        old.render(1)
        for (cancel in listOf(true, false)) {
            page.frames.value = SessionState()
            val started = CompletableDeferred<Unit>()
            val resume = CompletableDeferred<Unit>()
            val pending = launch {
                days.sync(page, page.frames.value, days.panel) {
                    started.complete(Unit)
                    resume.await()
                    NotebookFields(hits)
                }
            }
            started.await()
            assertTrue(days.months.isEmpty())
            assertTrue(search.months.isEmpty())
            assertEquals(0, days.panel.size)
            old.clicks.first()()
            assertTrue(opened.isEmpty())
            if (cancel) {
                pending.cancelAndJoin()
            } else {
                days.leave(0)
                chip().open()
                revealed = { hits.take(1) }
                render()
                resume.complete(Unit)
                pending.join()
                days.select(9, 4)
                render()
                column.render(0)
                assertEquals(listOf("heading 2021"), column.labels)
                assertEquals(2, days.panel.size)
            }
        }
    }
}
