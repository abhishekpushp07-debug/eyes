package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.ForensicsA11y.Board
import studio.surfaces.ForensicsA11y.Timeline
import studio.surfaces.ReadingSemantics.Action
import studio.surfaces.clock.ClockLanes
import studio.surfaces.clock.ClockModel
import studio.surfaces.clock.ClockModel.Lane
import studio.surfaces.clock.ClockModel.Mark
import studio.surfaces.cross.GatherBoard
import studio.surfaces.lists.LinkerCarry
import studio.surfaces.lists.ListLinker
import studio.surfaces.lists.ListLinker.Column
import studio.surfaces.lists.ListLinker.Row
import studio.surfaces.tool.PictureRows.Span

/** Synthetic questions. Selection, removal, confirmation and submission use only the displayed actions. */
class ForensicsA11yTest {
    private val spoken = mutableListOf<String>()
    private val words = ForensicsA11y.Lexicon(
        "From here", "To here", "Choose row", "Tie selected", "Untie", "Send", "Confirm", "Cannot be changed",
        time = { if (it.from == it.to) "${it.from}" else "${it.from}–${it.to}" },
        summary = { rows, locked ->
            rows.joinToString(", ", if (locked) "Locked " else "") { (source, text) -> "$source $text" }
        },
    )
    private val clock = ClockModel(listOf(
        Lane("A", listOf(Mark("Repeat", Span(40), "a0"), Mark("Span", Span(15, 35), "a1"))),
        Lane("B", listOf(Mark<String>("Single", Span(10)))),
        Lane("C", listOf(Mark("Repeat", Span(10), "c0"))),
    ))
    private val columns = listOf("A", "B", "C").map { heading ->
        Column(heading, listOf(Row("${heading}0", "x"), Row("${heading}1", "y"), Row("${heading}2", "y")))
    }
    private val times = mutableListOf<ClockLanes.Answer<String>>()
    private val sets = mutableListOf<GatherBoard.Answer<String>>()
    private fun reader(commit: Boolean = false) = ForensicsA11y(words, commit, spoken::add)
    private fun Action?.press() = assertTrue(requireNotNull(this).perform())
    private fun Timeline.press(index: Int, label: String) =
        statements[index].actions.single { it.label == label }.press()
    private fun Board.choose(column: Int, row: Int) = groups[column].radios[row].choose.press()

    @Test fun mergedTimeOrderAndCrossLaneIntervalThroughActionsOnly() {
        val lanes = reader().Lanes(clock, true, true, times::add)
        val first = lanes.read()
        assertEquals(listOf("B", "C", "A", "A"), first.statements.map { it.source })
        assertEquals(listOf("10", "10", "15–35", "40"), first.statements.map { it.time })
        assertEquals(listOf("Single", "Repeat", "Span", "Repeat"), first.statements.map { it.text })
        assertEquals("From here", first.statements[0].actions.single().label)
        assertEquals("Choose row", first.statements[2].actions.single().label)
        first.press(0, "From here")
        val second = lanes.read()
        assertTrue(second.statements[0].selected)
        assertNull(second.answer)
        second.press(3, "To here")
        val ready = lanes.read()
        assertEquals(listOf(true, false, false, true), ready.statements.map { it.selected })
        ready.answer.press()
        assertFalse(requireNotNull(ready.answer).perform())
        assertEquals(listOf(ClockLanes.Time(10, 40)), times)
        assertTrue(spoken.isEmpty())
    }

    @Test fun replacingTheStartDoesNotCompleteAnIntervalOrLeaveTheOldAnswerLive() {
        val lanes = reader().Lanes(clock, false, true, times::add)
        assertTrue(lanes.read().statements[2].actions.isEmpty())
        lanes.read().press(3, "From here")
        lanes.read().press(0, "To here")
        val old = lanes.read()
        old.press(0, "From here")
        assertFalse(requireNotNull(old.answer).perform())
        lanes.read().press(1, "From here")
        assertNull(lanes.read().answer)
        lanes.read().press(0, "To here")
        lanes.read().answer.press()
        assertEquals(listOf(ClockLanes.Time(10, 10)), times)
    }

    @Test fun rowOnlyFormReadsRangeRowsAndSkipsMessageTargets() {
        val lanes = reader().Lanes(clock, true, false, times::add)
        assertTrue(lanes.read().statements.first().actions.isEmpty())
        lanes.read().press(2, "Choose row")
        lanes.read().answer.press()
        assertEquals(listOf(ClockLanes.Row("a1")), times)
    }

    @Test fun cancellingAnUnfinishedIntervalRestoresNeitherItsStartNorThePreviousAnswer() {
        val host = reader()
        val lanes = host.Lanes(clock, true, true, times::add)
        lanes.read().press(2, "Choose row")
        lanes.read().press(0, "From here")
        val pending = lanes.read()
        assertTrue(pending.statements.first().selected)
        val end = pending.statements.last().actions.single { it.label == "To here" }
        host.cancel()
        assertFalse(end.perform())
        val restored = lanes.read()
        assertNull(restored.answer)
        assertFalse(restored.statements.any { it.selected })
        assertFalse(restored.statements.any { row -> row.actions.any { it.label == "To here" } })
        restored.press(3, "From here")
        lanes.read().press(1, "To here")
        lanes.read().answer.press()
        assertEquals(listOf(ClockLanes.Time(10, 40)), times)
    }

    @Test fun unfinishedSelectionsBelongToOneInstrumentAndOneLivePreview() {
        var preview: Any = listOf(1)
        val host = ForensicsA11y(words, false, spoken::add) { preview }
        val lanes = host.Lanes(clock, false, true, times::add)
        val list = host.Lists(ListLinker(columns), send = sets::add)
        lanes.read().press(0, "From here")
        list.read().choose(1, 0)
        assertFalse(lanes.read().statements.first().selected)
        assertFalse(list.read().groups[1].radios[0].selected)
        list.read().choose(0, 1)
        list.read().choose(1, 1)
        val staleTie = requireNotNull(list.read().tieSelected)
        preview = listOf(1)
        assertFalse(staleTie.perform())
        assertNull(list.read().tieSelected)
        list.read().choose(2, 1)
        assertNull(list.read().tieSelected)
        list.read().choose(1, 0)
        list.read().tieSelected.press()
        list.read().answer.press()
        assertEquals(GatherBoard.SetOf(setOf("B0", "C1")), sets.single())
    }

    @Test fun interruptionClearsTheUnfinishedSecondTieButKeepsTheFirstForFreshConfirmation() {
        val host = reader(true)
        val list = host.Lists(ListLinker(columns, maxTies = 2), send = sets::add)
        list.read().choose(1, 1)
        list.read().choose(2, 2)
        list.read().tieSelected.press()
        list.read().answer.press()
        list.read().choose(0, 0)
        assertNull(list.read().answer)
        host.cancel()
        val restored = list.read()
        assertEquals("B y, C y", restored.ties.single().summary)
        assertFalse(restored.groups[0].radios[0].selected)
        assertEquals("Send", restored.answer?.label)
        restored.answer.press()
        assertTrue(sets.isEmpty())
        list.read().answer.press()
        assertEquals(GatherBoard.SetOf(setOf("B1", "C2")), sets.single())
        assertEquals(listOf("Cannot be changed"), spoken)
    }

    @Test fun bothQuestionsUseColumnRadiosAndTheSecondSubmitsOnlyItsOwnTie() {
        val first = reader().Lists(ListLinker(columns), send = sets::add)
        assertEquals(listOf("A", "B", "C"), first.read().groups.map { it.heading })
        first.read().choose(2, 1)
        first.read().choose(2, 0)
        assertEquals(listOf(true, false, false), first.read().groups[2].radios.map { it.selected })
        assertNull(first.read().tieSelected)
        first.read().choose(0, 0)
        first.read().choose(1, 0)
        val ready = first.read()
        assertEquals("Tie selected", ready.tieSelected?.label)
        ready.tieSelected.press()
        assertEquals("A x, B x, C x", first.read().ties.single().summary)
        first.read().answer.press()
        assertEquals(GatherBoard.SetOf(setOf("A0", "B0", "C0")), sets.single())

        val resolved = (sets.single() as GatherBoard.SetOf).items
        val carry = requireNotNull(LinkerCarry.open(columns, resolved, allowNone = true))
        val second = reader(true).Lists(carry, sets::add)
        val locked = second.read().ties.single()
        assertEquals("Locked A x, B x, C x", locked.summary)
        assertNull(locked.untie)
        assertNull(second.read().groups[0].radios[0].choose)
        second.read().choose(1, 2)
        assertNull(second.read().answer)
        second.read().choose(0, 1)
        second.read().tieSelected.press()
        val board = second.read()
        assertEquals("A y, B y", board.ties.last().summary)
        assertEquals("Send", board.answer?.label)
        board.answer.press()
        assertEquals(1, sets.size)
        assertFalse(requireNotNull(board.answer).perform())
        assertEquals("Confirm", second.read().answer?.label)
        second.read().answer.press()
        assertEquals(listOf("Cannot be changed"), spoken)
        assertEquals(2, sets.size)
        assertEquals(GatherBoard.SetOf(setOf("A1", "B2")), sets.last())
    }

    @Test fun carriedRowsStayLockedEvenAfterAnExternalEdit() {
        val carry = requireNotNull(LinkerCarry.open(columns, setOf("A2", "B2"), allowNone = true))
        val list = reader().Lists(carry, sets::add)
        assertNull(list.read().groups[0].radios[2].choose)
        assertNotNull(list.read().groups[0].radios[1].choose)
        assertTrue(carry.linker.tieSelected(mapOf(0 to 2, 1 to 1)))
        assertNull(list.read().answer)
        list.read().ties.last().untie.press()
        list.read().answer.press()
        assertEquals(GatherBoard.Nothing, sets.single())
    }

    @Test fun invalidLegacyCarryCannotBecomeASpokenTie() {
        val host = reader()
        for (bad in listOf(mapOf(0 to 1), mapOf(0 to 3, 1 to 0), mapOf(-1 to 0, 1 to 0))) {
            assertThrows(IllegalArgumentException::class.java) { host.Lists(ListLinker(columns), bad, sets::add) }
        }
    }

    @Test fun replacementOrExpiryBetweenPressesInvalidatesEvenAnEqualLookingPreview() {
        var preview: Any? = listOf(0)
        val host = ForensicsA11y(words, true, spoken::add) { preview }
        val lanes = host.Lanes(clock, true, false, times::add)
        lanes.read().press(2, "Choose row")
        lanes.read().answer.press()
        val old = requireNotNull(lanes.read().answer)
        preview = listOf(0)
        assertFalse(old.perform())
        assertEquals("Send", lanes.read().answer?.label)
        lanes.read().answer.press()
        val armed = requireNotNull(lanes.read().answer)
        preview = null
        assertFalse(armed.perform())
        assertNull(lanes.read().answer)
        assertFalse(lanes.read().statements[2].actions.single().perform())
        preview = Any()
        lanes.read().answer.press()
        val interrupted = requireNotNull(lanes.read().answer)
        host.cancel()
        assertFalse(interrupted.perform())
        lanes.read().answer.press()
        assertTrue(times.isEmpty())
        val final = requireNotNull(lanes.read().answer)
        final.press()
        assertFalse(final.perform())
        assertEquals(listOf(ClockLanes.Row("a1")), times)
        assertEquals(listOf("Cannot be changed"), spoken)
    }

    @Test fun cancellationDuringValidationCannotArmOrEditTheReplacedPicture() {
        val host = reader(true)
        val revision = Any()
        var interrupted = false
        fun read() = host.picture("A", "B", listOf("Oval"), { it }, { fail() }, {
            if (interrupted) host.cancel()
            revision
        }) { error("stale press") }
        val first = read()
        interrupted = true
        assertFalse(first.places.single().perform())
        interrupted = false
        val send = requireNotNull(read().answer)
        interrupted = true
        assertFalse(send.perform())
        interrupted = false
        assertEquals("Send", read().answer?.label)
    }

    @Test fun equalPictureReplacementDuringPreviewLookupRetiresActionsSpeechAndConfirmation() {
        var revision: Any = listOf(1)
        var replace = false
        val host = ForensicsA11y(words, true, spoken::add) {
            if (replace) revision = listOf(1)
            replace = false
            Unit
        }
        val chosen = mutableListOf<String>()
        var sent = 0
        fun read() = host.picture("A", "B", listOf("Oval"), { it }, chosen::add, { revision }) {
            sent++
            true
        }
        val old = read().places.single()
        replace = true
        assertFalse(old.perform())
        assertTrue(chosen.isEmpty())
        read().places.single().press()
        assertEquals(listOf("Oval"), chosen)
        read()
        val arrival = host.stagedArrival()
        replace = true
        assertFalse(arrival("Old"))
        read().answer.press()
        val confirm = requireNotNull(read().answer)
        assertEquals("Confirm", confirm.label)
        replace = true
        assertFalse(confirm.perform())
        val fresh = requireNotNull(read().answer)
        assertEquals("Send", fresh.label)
        fresh.press()
        assertEquals(0, sent)
        read().answer.press()
        assertEquals(1, sent)
        assertEquals(listOf("Cannot be changed"), spoken)
    }

    @Test fun secondLookupCannotArmOrSubmitAfterAnEditOrAnIdenticalRedraw() {
        for (armed in listOf(false, true)) for (redraw in listOf(false, true)) {
            var revision = Any()
            var remaining = 0
            var interrupt: () -> Unit = {}
            val host = ForensicsA11y(words, true, spoken::add) {
                if (remaining > 0 && --remaining == 0) interrupt()
                Unit
            }
            var sent = 0
            fun answer() = requireNotNull(host.picture("A", "B", listOf("Oval"), { it }, { fail() }, { revision }) {
                sent++
                true
            }.answer)
            if (armed) answer().press()
            val old = answer()
            interrupt = { if (redraw) answer() else revision = Any() }
            remaining = 2
            assertFalse(old.perform())
            assertEquals(0, remaining)
            assertFalse(old.perform())
            val fresh = answer()
            assertEquals("Send", fresh.label)
            fresh.press()
            assertEquals(0, sent)
            answer().press()
            assertEquals(1, sent)
        }
    }

    @Test fun cancellingTheMountInsideTheConfirmLookupRequiresTwoNewPresses() {
        var remaining = 0
        var interrupt: () -> Unit = {}
        val host = ForensicsA11y(words, true, spoken::add) {
            if (remaining > 0 && --remaining == 0) interrupt()
            Unit
        }
        val lanes = host.Lanes(clock, true, false, times::add)
        var shown: Timeline? = null
        fun mount() = host.Mount(lanes::read) { shown = it }
        val old = mount()
        requireNotNull(shown).press(2, "Choose row")
        requireNotNull(shown).answer.press()
        val confirm = requireNotNull(shown?.answer)
        assertEquals("Confirm", confirm.label)
        val late = host.stagedArrival()
        interrupt = {
            old.dismiss()
            assertNull(shown)
            mount()
        }
        remaining = 2
        assertFalse(confirm.perform())
        assertEquals(0, remaining)
        old.dismiss()
        assertFalse(confirm.perform())
        assertFalse(late("Late"))
        assertEquals("Send", shown?.answer?.label)
        requireNotNull(shown).answer.press()
        assertTrue(times.isEmpty())
        assertEquals("Confirm", shown?.answer?.label)
        requireNotNull(shown).answer.press()
        assertNull(shown)
        assertEquals(listOf(ClockLanes.Row("a1")), times)
        assertEquals(listOf("Cannot be changed"), spoken)
    }

    @Test fun aMountReplacedDuringRefreshCannotStealTheNewPagesActions() {
        for (remount in listOf(true, false)) for (lookup in 1..2) {
            val previous = times.size
            var remaining = 0
            var replace: () -> Unit = {}
            val host = ForensicsA11y(words, true, spoken::add) {
                if (remaining > 0 && --remaining == 0) replace()
                Unit
            }
            var shown: Timeline? = null
            val lanes = host.Lanes(clock, true, false, times::add)
            val old = host.Mount(lanes::read) { shown = it }
            var latest: Timeline? = null
            replace = {
                if (remount) host.Mount(lanes::read) { shown = it } else old.refresh()
                latest = shown
            }
            remaining = lookup
            old.refresh()
            assertEquals(0, remaining)
            if (remount) old.dismiss()
            assertSame(latest, shown)
            requireNotNull(shown).press(2, "Choose row")
            requireNotNull(shown).answer.press()
            assertEquals(previous, times.size)
            requireNotNull(shown).answer.press()
            assertEquals(ClockLanes.Row("a1"), times.last())
        }
        assertEquals(4, times.size)
    }

    @Test fun equalSpokenRowsKeepDistinctMergedPositionsThroughConfirmation() {
        val model = ClockModel(listOf(
            Lane("Record", listOf(Mark("Same", Span(5), "a"))),
            Lane("Record", listOf(Mark("Same", Span(5), "b"), Mark("2. Same", Span(5), "c"))),
        ))
        val lanes = reader(true).Lanes(model, true, true, times::add)
        val rows = lanes.read().statements
        assertEquals(listOf("1. Same", "2. Same", "3. 2. Same"), rows.map { it.text })
        rows[1].actions.single { it.label == "Choose row" }.press()
        val send = requireNotNull(lanes.read().answer)
        assertEquals("Send 2", send.label)
        send.press()
        assertTrue(times.isEmpty())
        val confirm = requireNotNull(lanes.read().answer)
        assertEquals("Confirm 2", confirm.label)
        confirm.press()
        assertEquals(listOf(ClockLanes.Row("b")), times)
    }

    @Test fun clearingAnOldMountCannotOverwriteANewerMountInstalledByItsDismissal() {
        val host = reader(true)
        val lanes = host.Lanes(clock, true, false, times::add)
        var newest: Timeline? = null
        var superseded = 0
        host.Mount(lanes::read) { retired ->
            if (retired == null) host.Mount(lanes::read) { newest = it }
        }
        val stale = host.Mount(lanes::read) { if (it != null) superseded++ }
        assertEquals(0, superseded)
        stale.refresh()
        stale.dismiss()
        requireNotNull(newest).press(2, "Choose row")
        requireNotNull(newest).answer.press()
        assertTrue(times.isEmpty())
        requireNotNull(newest).answer.press()
        assertEquals(listOf(ClockLanes.Row("a1")), times)
        assertNull(newest)
    }

    @Test fun localizedPositionsStayDistinctEvenWhenTheFormatterRepeatsOrReturnsBlank() {
        val model = ClockModel(listOf(Lane("Record", listOf(
            Mark("Same", Span(4), "a"), Mark("Same", Span(5), "b"),
        ))))
        for (format in listOf<(Int) -> String>({ "Line $it" }, { "Line" }, { if (it == 2) " " else "Line" })) {
            val labels = ForensicsA11y.Lexicon(
                "From", "To", "Select", "Tie", "Untie", "Send", "Confirm", "Final",
                time = { "Morning" }, summary = { _, _ -> error("unexpected tie") }, lineNumber = format,
            )
            val lanes = ForensicsA11y(labels, true, spoken::add).Lanes(model, false, true, times::add)
            val numbers = if (format(2) == "Line 2") listOf("Line 1", "Line 2") else listOf("1", "2")
            val rows = lanes.read().statements
            assertEquals(numbers.map { "$it. Same" }, rows.map { it.text })
            rows.last().actions.single().press()
            lanes.read().press(0, "To")
            val send = requireNotNull(lanes.read().answer)
            assertEquals("Send ${numbers.joinToString()}", send.label)
            send.press()
            val confirm = requireNotNull(lanes.read().answer)
            assertEquals("Confirm ${numbers.joinToString()}", confirm.label)
            confirm.press()
        }
        assertEquals(List(3) { ClockLanes.Time(4, 5) }, times)
    }

    @Test fun untyingDisarmsConfirmationAndAllowsAnExplicitEmptyAnswer() {
        val list = reader(true).Lists(ListLinker(columns, allowNone = true), send = sets::add)
        list.read().choose(0, 1)
        list.read().choose(1, 2)
        list.read().tieSelected.press()
        list.read().answer.press()
        val armed = list.read()
        assertEquals("Untie", armed.ties.single().untie?.label)
        armed.ties.single().untie.press()
        assertFalse(requireNotNull(armed.answer).perform())
        assertTrue(list.read().ties.isEmpty())
        list.read().answer.press()
        assertTrue(sets.isEmpty())
        list.read().answer.press()
        assertEquals(GatherBoard.Nothing, sets.single())
        assertEquals(listOf("Cannot be changed"), spoken)
    }

    @Test fun aSecondTieCanBeReadAndThePlayerCanReturnToTheFirst() {
        val list = reader().Lists(ListLinker(columns, maxTies = 2), send = sets::add)
        for (row in 0..1) {
            list.read().choose(0, row)
            list.read().choose(2, row)
            list.read().tieSelected.press()
            assertNull(list.read().groups[2].radios[row].choose)
        }
        val board = list.read()
        assertEquals(listOf("A x, C x", "A y, C y"), board.ties.map { it.summary })
        assertEquals(listOf(false, true), board.ties.map { it.active })
        board.ties.first().choose.press()
        assertTrue(list.read().ties.first().active)
        list.read().answer.press()
        assertEquals(GatherBoard.SetOf(setOf("A0", "C0")), sets.single())
    }

    @Test fun anExternalEditBackToEmptyCannotReuseAConfirmation() {
        val source = ListLinker(columns, allowNone = true)
        val list = reader(true).Lists(source, send = sets::add)
        list.read().answer.press()
        val old = list.read()
        assertTrue(source.tap(0, 1))
        assertTrue(source.tap(0, 1))
        assertFalse(requireNotNull(old.answer).perform())
        list.read().answer.press()
        assertTrue(sets.isEmpty())
        list.read().answer.press()
        assertEquals(GatherBoard.Nothing, sets.single())
    }

    @Test fun compareOffersExistingRegionsAndElsewhereBeforeSeparateConfirmation() {
        val reader = reader(true)
        val places = listOf(1 to "Oval", 2 to "Oval", null to "Elsewhere")
        val selected = mutableListOf<Int?>()
        val sent = mutableListOf<Int?>()
        var revision = Any()
        fun read() = reader.picture(
            "Before", "After", places, { it.second }, { selected.add(it.first) }, { revision },
            if (selected.isEmpty()) null else { { sent.add(selected.last()) } },
        )
        val first = read()
        assertEquals("Before", first.earlier)
        assertEquals("After", first.later)
        assertNull(first.answer)
        assertEquals(listOf("Oval", "Oval", "Elsewhere"), first.places.map { it.label })
        first.places[1].press()
        assertEquals(2, selected.single())
        read().answer.press()
        val stale = read()
        revision = Any()
        assertFalse(requireNotNull(stale.answer).perform())
        read().answer.press()
        read().places.last().press()
        read().answer.press()
        assertTrue(sent.isEmpty())
        read().answer.press()
        assertNull(sent.single())
        assertEquals(listOf("Cannot be changed"), spoken)
    }

    @Test fun anArmedPressCannotTransferToAnotherInstrumentOrBack() {
        val host = reader(true)
        val list = host.Lists(ListLinker(columns, allowNone = true), send = sets::add)
        val lanes = host.Lanes(clock, true, false, times::add)
        lanes.read().press(2, "Choose row")
        lanes.read().answer.press()
        assertEquals("Confirm", lanes.read().answer?.label)
        list.read().answer.press()
        assertTrue(sets.isEmpty())
        lanes.read().answer.press()
        assertTrue(times.isEmpty())
        lanes.read().answer.press()
        assertEquals(listOf(ClockLanes.Row("a1")), times)
        assertEquals(listOf("Cannot be changed"), spoken)
    }

    @Test fun normalAndWhileViewingArrivalsShareSpeechAndDepartureRetiresActions() {
        val reader = reader(true)
        val list = reader.Lists(ListLinker(columns, allowNone = true), send = sets::add)
        reader.arrival("Ordinary")
        list.read().answer.press()
        reader.arrival("Staged")
        val armed = list.read()
        assertEquals("Confirm", armed.answer?.label)
        reader.depart()
        reader.arrival("Stale")
        assertFalse(requireNotNull(armed.answer).perform())
        assertTrue(sets.isEmpty())
        assertEquals(listOf("Cannot be changed", "Ordinary", "Staged"), spoken)
    }

    @Test fun anExternalChoiceChangeKeepsTheInstrumentButCancelsConfirmationEvenOnReturn() {
        val host = reader(true)
        val owner = Any()
        val first = listOf(1)
        host.Page(owner, first).answer { error("one press") }.press()
        val armed = host.Page(owner, first)
        assertTrue(armed.sameChoice)
        val confirm = requireNotNull(armed.answer { error("retired") })
        assertEquals("Confirm", confirm.label)
        val replaced = host.Page(owner, listOf(1))
        assertTrue(replaced.continued)
        assertFalse(replaced.sameChoice)
        assertFalse(confirm.perform())
        val restored = host.Page(owner, first)
        assertFalse(restored.sameChoice)
        assertEquals("Send", restored.answer { error("reused confirmation") }?.label)
        host.cancel()
        assertFalse(host.Page(owner, first).continued)
    }

    @Test fun stagedSpeechFollowsOnlyTheCapturedMountAndLeavesConfirmationUsable() {
        var preview: Any = listOf(1)
        val host = ForensicsA11y(words, true, spoken::add) { preview }
        val lanes = host.Lanes(clock, true, false, times::add)
        val absent = host.stagedArrival()
        var shown: Timeline? = null
        fun mount() = host.Mount(lanes::read) { shown = it }
        val old = mount()
        assertFalse(absent("Before"))
        val first = host.stagedArrival()
        requireNotNull(shown).press(2, "Choose row")
        assertFalse(first("Redrawn"))
        requireNotNull(shown).answer.press()
        val stale = host.stagedArrival()
        val retired = requireNotNull(shown?.answer)
        preview = listOf(1)
        assertFalse(stale("Replaced"))
        assertFalse(retired.perform())
        mount()
        old.dismiss()
        assertEquals("Send", shown?.answer?.label)
        requireNotNull(shown).answer.press()
        val active = host.stagedArrival()
        assertTrue(active("Staged"))
        assertEquals("Confirm", shown?.answer?.label)
        assertTrue(times.isEmpty())
        requireNotNull(shown).answer.press()
        assertNull(shown)
        assertFalse(active("Late"))
        assertEquals(listOf(ClockLanes.Row("a1")), times)
        assertEquals(listOf("Cannot be changed", "Staged"), spoken)
    }

    @Test fun pageSpeechRequiresALivePreviewAndLeavesTheArmedActionUsable() {
        var preview: Any? = Any()
        val host = ForensicsA11y(words, true, spoken::add) { preview }
        val owner = Any()
        val stale = host.Page(owner)
        preview = Any()
        assertFalse(stale.speak("Replaced"))
        preview = null
        assertFalse(host.Page(owner).speak("Inactive"))
        preview = Any()
        val interrupted = host.Page(owner) {
            host.cancel()
            true
        }
        assertFalse(interrupted.speak("Interrupted"))
        val first = host.Page(owner)
        first.answer { error("single press") }.press()
        assertFalse(first.speak("Consumed"))
        val armed = host.Page(owner)
        val confirm = requireNotNull(armed.answer { true })
        assertEquals("Confirm", confirm.label)
        assertTrue(armed.speak("Visible"))
        confirm.press()
        assertFalse(host.Page(owner).speak("Closed"))
        assertEquals(listOf("Cannot be changed", "Visible"), spoken)
    }

    @Test fun passiveUpdatesRequireTheVisiblePageAndCannotReenterItsActions() {
        val host = reader(true)
        val owner = Any()
        val first = host.Page(owner)
        assertFalse(first.continued)
        val arm = requireNotNull(first.answer { error("single press") })
        assertFalse(first.observe {
            assertFalse(arm.perform())
            assertFalse(first.speak("Nested"))
            false
        })
        arm.press()
        assertFalse(first.observe { error("consumed") })
        val armed = host.Page(owner)
        assertTrue(armed.continued)
        assertTrue(armed.observe { true })
        val current = host.Page(owner)
        assertTrue(current.continued)
        assertFalse(armed.observe { error("replaced") })
        val confirm = requireNotNull(current.answer { true })
        assertEquals("Confirm", confirm.label)
        confirm.press()
        val closed = host.Page(owner)
        assertFalse(closed.continued)
        assertFalse(closed.observe { error("closed") })
        assertEquals(listOf("Cannot be changed"), spoken)
    }

    @Test fun returningToTheSameOwnerAfterAnInterruptionBeginsANewObservation() {
        var preview: Any? = Any()
        val host = ForensicsA11y(words, false, spoken::add) { preview }
        val owner = Any()
        val old = host.Page(owner)
        preview = Any()
        assertFalse(old.observe { error("old preview") })
        val restored = host.Page(owner)
        assertFalse(restored.continued)
        host.cancel()
        assertFalse(restored.observe { error("cancelled") })
        assertFalse(host.Page(owner).continued)
        assertFalse(host.Page(Any()).continued)
        preview = null
        val absent = host.Page(owner)
        assertFalse(absent.continued)
        assertFalse(absent.observe { error("absent") })
        preview = Any()
        val live = host.Page(owner)
        assertFalse(live.continued)
        assertTrue(live.observe { true })
        host.depart()
        assertFalse(live.observe { error("departed") })
    }
}
