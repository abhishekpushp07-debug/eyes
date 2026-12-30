package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.clock.ClockLanes
import studio.surfaces.clock.ClockLanes.Hit
import studio.surfaces.clock.ClockModel
import studio.surfaces.clock.ClockModel.Lane
import studio.surfaces.clock.ClockModel.Mark
import studio.surfaces.clock.LaneAnswer
import studio.surfaces.compare.HeardAgainstRead
import studio.surfaces.compare.HeardAgainstRead.Line
import studio.surfaces.cross.CaseBoard
import studio.surfaces.cross.ExhibitTray
import studio.surfaces.cross.GatherBoard.Removal
import studio.surfaces.search.DaySearch
import studio.surfaces.search.DaySearch.Hit as DayHit
import studio.surfaces.search.DaySearch.Row
import studio.surfaces.search.DaySearch.Source
import studio.surfaces.tool.PictureRows.Span

class CaseA11yTest {
    private val speech = mutableListOf<String>()
    private val words = ForensicsA11y.Lexicon(
        "From", "To", "Select", "Tie", "Untie", "Send", "Confirm", "Final",
        time = { if (it.from == it.to) "${it.from}" else "${it.from}–${it.to}" },
        summary = { _, _ -> error("unexpected tie") },
    )
    private val model = ClockModel(listOf(
        Lane("A", listOf(Mark("Same", Span(30), "a3"), Mark("Span", Span(10, 30), "a1"))),
        Lane("B", listOf(Mark("Same", Span(10), "b2"), Mark("Same", Span(5), "b1"))),
        Lane("C", listOf(Mark<String>("Same", Span(15)))),
    ))
    private val sent = mutableListOf<ClockLanes.Answer<String>>()
    private fun case(commit: Boolean) = CaseA11y(ForensicsA11y(words, commit, speech::add))
    private val lines = listOf(Line("Same", 1), Line("Other", 2), Line("Same", 3))
    private val notes = listOf("One", "Two")
    private val chosen = mutableListOf<Int>()

    private fun CaseA11y.read(question: HeardAgainstRead<Int>) = hearing(
        question, "Document", "Note", "Play", "Pause", { question.playback(it, 0) }, chosen::add,
    )

    @Test fun playAndDocumentAreIndependentRegionsAndOnlyTheLineIsSubmitted() {
        val host = case(true)
        val question = HeardAgainstRead(lines, notes)
        fun read() = host.read(question)
        val first = read()
        assertNull(first.switch)
        assertEquals("Document", first.document?.heading)
        assertEquals("Note", first.note.heading)
        assertEquals(notes, first.note.sentences)
        assertEquals("Play", first.note.control?.label)
        assertTrue(requireNotNull(first.note.control).perform())
        val page = read()
        assertEquals("Pause", page.note.control?.label)
        assertEquals(listOf(0, 1), page.note.highlighted)
        assertNull(page.answer)
        val rows = requireNotNull(page.document).radios
        assertEquals(listOf("1. Same", "2. Other", "3. Same"), rows.map { it.text })
        assertTrue(requireNotNull(rows.last().choose).perform())
        assertEquals(listOf(false, false, true), requireNotNull(read().document).radios.map { it.selected })
        assertTrue(requireNotNull(read().answer).perform())
        assertTrue(chosen.isEmpty())
        assertTrue(requireNotNull(read().answer).perform())
        assertEquals(listOf(3), chosen)
        assertEquals(listOf("Final"), speech)
    }

    @Test fun markedPlaybackFollowsTheVisibleSentenceWithoutChangingTheDocumentAnswer() {
        val question = HeardAgainstRead(lines, listOf("Same", "Same"), listOf(10L, 20L))
        val host = CaseA11y(ForensicsA11y(words, true, speech::add) { question.answer ?: question })
        assertTrue(requireNotNull(host.read(question).document?.radios?.last()?.choose).perform())
        val shown = question.answer
        assertTrue(requireNotNull(host.read(question).answer).perform())
        val prior = mutableListOf<CaseA11y.Note>()
        for (position in listOf(9L, 10L, 20L, 15L)) {
            assertTrue(question.playback(true, position))
            val page = host.read(question)
            prior.add(page.note)
            for (index in question.sentences.indices) {
                assertEquals(question.highlighted(index), index in page.note.highlighted)
            }
            assertEquals(listOf(false, false, true), requireNotNull(page.document).radios.map { it.selected })
            assertSame(shown, question.answer)
            assertEquals("Confirm 3", page.answer?.label)
        }
        assertTrue(question.playback(false, 15L))
        val paused = host.read(question)
        assertTrue(paused.note.highlighted.isEmpty())
        assertEquals(listOf(emptyList(), listOf(0), listOf(1), listOf(0)), prior.map { it.highlighted })
        assertTrue(requireNotNull(paused.answer).perform())
        assertEquals(listOf(3), chosen)
        assertEquals(listOf("Final"), speech)
    }

    @Test fun switchingToTheNoteRetiresTheAnswerAndLeavesPlaybackAvailable() {
        val host = case(true)
        val question = HeardAgainstRead(lines, notes, narrow = true)
        fun read() = host.read(question)
        assertTrue(requireNotNull(read().note.control).perform())
        assertTrue(requireNotNull(read().document?.radios?.first()?.choose).perform())
        assertTrue(requireNotNull(read().answer).perform())
        val armed = read()
        assertTrue(armed.note.sentences.isEmpty())
        assertTrue(armed.note.highlighted.isEmpty())
        assertEquals("Note", armed.switch?.label)
        assertTrue(requireNotNull(armed.switch).perform())
        assertFalse(requireNotNull(armed.answer).perform())
        val note = read()
        assertNull(note.document)
        assertNull(note.answer)
        assertEquals(notes, note.note.sentences)
        assertEquals(listOf(0, 1), note.note.highlighted)
        assertEquals("Pause", note.note.control?.label)
        assertTrue(requireNotNull(note.note.control).perform())
        assertTrue(requireNotNull(read().switch).perform())
        assertEquals("Send 1", read().answer?.label)
        assertTrue(requireNotNull(read().answer).perform())
        assertTrue(chosen.isEmpty())
        assertTrue(requireNotNull(read().answer).perform())
        assertEquals(listOf(1), chosen)
    }

    @Test fun playbackRequestsKeepConfirmationAndOnlySampledChangesAreSpoken() {
        val question = HeardAgainstRead(lines, notes, listOf(10L, 20L), narrow = true)
        val reader = ForensicsA11y(words, true, speech::add) { question.answer ?: question }
        val host = CaseA11y(reader)
        val requests = mutableListOf<Boolean>()
        fun read() = host.hearing(
            question, "Document", "Note", "Play", "Pause", requests::add, chosen::add,
            playbackState = { if (it) "Playing" else "Paused" },
        )
        assertTrue(requireNotNull(read().document?.radios?.last()?.choose).perform())
        assertTrue(requireNotNull(read().answer).perform())
        assertTrue(requireNotNull(read().note.control).perform())
        assertEquals("Play", read().note.control?.label)
        assertEquals(listOf("Final"), speech)
        for (position in listOf(10L, 20L, 10L)) {
            assertTrue(question.playback(true, position))
            assertEquals("Confirm 3", read().answer?.label)
        }
        assertEquals(listOf("Final", "Playing"), speech)
        assertTrue(requireNotNull(read().note.control).perform())
        assertEquals(listOf(true, false), requests)
        assertTrue(question.playback(false, 20L))
        val confirm = requireNotNull(read().answer)
        assertEquals("Confirm 3", confirm.label)
        assertTrue(confirm.perform())
        assertEquals(listOf(3), chosen)
        assertTrue(question.playback(true, 30L))
        assertNull(read().answer)
        assertEquals(listOf("Final", "Playing", "Paused"), speech)
    }

    @Test fun choosingTheCheckedRadioKeepsTheSameLineAndItsLiveConfirmation() {
        val question = HeardAgainstRead(lines, notes)
        val host = case(true)
        assertTrue(requireNotNull(host.read(question).document?.radios?.first()?.choose).perform())
        val selected = requireNotNull(question.answer)
        assertTrue(requireNotNull(host.read(question).answer).perform())
        val armed = host.read(question)
        assertTrue(requireNotNull(armed.document?.radios?.first()?.choose).perform())
        assertSame(selected, question.answer)
        assertFalse(requireNotNull(armed.answer).perform())
        val fresh = requireNotNull(host.read(question).answer)
        assertEquals("Confirm 1", fresh.label)
        assertTrue(chosen.isEmpty())
        assertTrue(fresh.perform())
        assertEquals(listOf(1), chosen)
    }

    @Test fun changingLinesBeforeTheDelayedSampleDrawsRetiresConfirmationButKeepsPlayback() {
        val question = HeardAgainstRead(lines, notes, listOf(0L, 10L))
        val reader = ForensicsA11y(words, true, speech::add)
        val host = CaseA11y(reader)
        val requests = mutableListOf<Boolean>()
        fun read() = host.hearing(
            question, "Document", "Note", "Play", "Pause", requests::add, chosen::add,
            playbackState = { if (it) "Playing" else "Paused" },
        )
        lateinit var page: CaseA11y.Hearing
        fun mount() = reader.Mount(::read) { if (it != null) page = it }
        val first = mount()
        assertTrue(requireNotNull(page.document?.radios?.first()?.choose).perform())
        assertTrue(requireNotNull(page.answer).perform())
        assertTrue(requireNotNull(page.note.control).perform())
        val pending = page
        assertEquals("Confirm 1", pending.answer?.label)
        assertEquals(listOf(true), requests)
        assertTrue(pending.note.sample(true, 10L))
        // The source words match. The numbered labels identify two different choices.
        assertTrue(requireNotNull(pending.document?.radios?.last()?.choose).perform())
        pending.note.redraw = { fail("retired note redrew") }
        assertFalse(pending.note.sample(false, 0L))
        assertFalse(requireNotNull(pending.answer).perform())
        assertEquals(listOf(false, false, true), requireNotNull(page.document).radios.map { it.selected })
        assertEquals(listOf(1), page.note.highlighted)
        assertEquals("Send 3", page.answer?.label)
        assertEquals(listOf("Final", "Playing"), speech)
        assertTrue(requireNotNull(page.answer).perform())
        val armed = page
        val selected = requireNotNull(question.answer)
        first.dismiss()
        val next = mount()
        assertFalse(armed.note.sample(false, 0L))
        assertFalse(requireNotNull(armed.answer).perform())
        assertSame(selected, question.answer)
        assertEquals("Send 3", page.answer?.label)
        assertTrue(requireNotNull(page.answer).perform())
        assertTrue(chosen.isEmpty())
        assertTrue(requireNotNull(page.answer).perform())
        assertEquals(listOf(3), chosen)
        assertEquals(listOf("Final", "Playing"), speech)
        next.dismiss()
    }

    @Test fun repeatedTextNamesTheExactDocumentPositionThroughADeferredPlayerTransition() {
        val question = HeardAgainstRead(
            listOf(Line("Same", 91), Line("1. Same", 73), Line("Same", 42)), notes, listOf(0L, 10L),
        )
        val reader = ForensicsA11y(words, true, speech::add)
        val host = CaseA11y(reader)
        val requests = mutableListOf<Boolean>()
        lateinit var page: CaseA11y.Hearing
        val mount = reader.Mount({
            host.hearing(question, "Document", "Note", "Play", "Pause", requests::add, chosen::add) {
                if (it) "Playing" else "Paused"
            }
        }) { if (it != null) page = it }
        fun select(label: String) {
            val radio = requireNotNull(page.document).radios.single { it.text == label }
            assertTrue(requireNotNull(radio.choose).perform())
        }
        assertEquals(listOf("1. Same", "2. 1. Same", "3. Same"), requireNotNull(page.document).radios.map { it.text })
        select("1. Same")
        assertTrue(requireNotNull(page.answer).perform())
        assertTrue(requireNotNull(page.note.control).perform())
        val pending = page
        assertEquals("Confirm 1", pending.answer?.label)
        select("3. Same")
        assertFalse(pending.note.sample(true, 0L))
        assertFalse(requireNotNull(pending.answer).perform())
        assertEquals("Send 3", page.answer?.label)
        assertTrue(requireNotNull(page.answer).perform())
        page.note.redraw = mount::refresh
        assertTrue(page.note.sample(true, 10L))
        assertEquals(listOf(1), page.note.highlighted)
        assertEquals("Confirm 3", page.answer?.label)
        assertEquals(listOf("Final", "Playing"), speech)
        assertEquals(listOf(true), requests)
        assertTrue(chosen.isEmpty())
        assertTrue(requireNotNull(page.answer).perform())
        assertEquals(listOf(42), chosen)
        mount.dismiss()
    }

    @Test fun replacingTheArmedLineDuringHighlightRequiresFreshLocalizedConfirmation() {
        val question = HeardAgainstRead(lines, notes, listOf(0L, 10L))
        val reader = ForensicsA11y(words, true, speech::add)
        val host = CaseA11y(reader) { "Ligne numéro $it" }
        lateinit var page: CaseA11y.Hearing
        val mount = reader.Mount({
            host.hearing(question, "Document", "Note", "Play", "Pause", { true }, chosen::add) {
                if (it) "Lecture" else "Pause"
            }
        }) { if (it != null) page = it }
        fun choose(label: String) {
            val row = requireNotNull(page.document).radios.single { it.text == label }
            assertTrue(requireNotNull(row.choose).perform())
        }
        choose("Ligne numéro 1. Same")
        assertTrue(requireNotNull(page.answer).perform())
        page.note.redraw = mount::refresh
        assertTrue(page.note.sample(true, 0L))
        assertEquals(listOf(0), page.note.highlighted)
        val armed = page
        assertEquals("Confirm Ligne numéro 1", armed.answer?.label)
        armed.note.redraw = { choose("Ligne numéro 3. Same") }
        assertTrue(armed.note.sample(true, 10L))
        assertEquals(listOf(1), page.note.highlighted)
        assertFalse(requireNotNull(armed.answer).perform())
        assertFalse(armed.note.sample(false, 0L))
        assertEquals("Send Ligne numéro 3", page.answer?.label)
        assertTrue(requireNotNull(page.answer).perform())
        page.note.redraw = mount::refresh
        assertTrue(page.note.sample(true, 0L))
        assertEquals("Confirm Ligne numéro 3", page.answer?.label)
        assertTrue(chosen.isEmpty())
        assertTrue(requireNotNull(page.answer).perform())
        assertEquals(listOf(3), chosen)
        assertEquals(listOf("Final", "Lecture"), speech)
        mount.dismiss()
    }

    @Test fun anEditOrCancellationDuringSampleValidationCannotAdvanceTheOldNote() {
        val question = HeardAgainstRead(lines, notes, listOf(0L, 10L))
        var interrupt: (() -> Unit)? = null
        val reader = ForensicsA11y(words, true, speech::add) {
            val pending = interrupt
            interrupt = null
            pending?.invoke()
            Unit
        }
        val host = CaseA11y(reader)
        lateinit var page: CaseA11y.Hearing
        fun mount() = reader.Mount({ host.read(question) }) { if (it != null) page = it }
        val first = mount()
        assertTrue(requireNotNull(page.document?.radios?.first()?.choose).perform())
        assertTrue(requireNotNull(page.answer).perform())
        val armed = page
        // A touch edit can replace the selection while the preview is being checked.
        interrupt = { assertTrue(question.choose(2)) }
        assertFalse(armed.note.sample(true, 10L))
        assertFalse(question.playing)
        assertFalse(requireNotNull(armed.answer).perform())
        first.refresh()
        assertEquals("Send 3", page.answer?.label)
        assertTrue(requireNotNull(page.answer).perform())
        val next = page
        interrupt = reader::cancel
        assertFalse(next.note.sample(true, 0L))
        assertFalse(question.playing)
        assertFalse(requireNotNull(next.answer).perform())
        val restored = mount()
        assertEquals("Send 3", page.answer?.label)
        assertTrue(requireNotNull(page.answer).perform())
        assertTrue(chosen.isEmpty())
        assertTrue(requireNotNull(page.answer).perform())
        assertEquals(listOf(3), chosen)
        assertEquals(listOf("Final"), speech)
        restored.dismiss()
    }

    @Test fun numberingUsesLocalizedDocumentPositionsOnlyWhenTheVisibleWordsRepeat() {
        val host = CaseA11y(ForensicsA11y(words, true, speech::add)) { "Line $it" }
        val unique = HeardAgainstRead(lines.take(2), listOf("Same", "Same"))
        val first = requireNotNull(host.read(unique).document).radios
        assertEquals(listOf("Same", "Other"), first.map { it.text })
        assertTrue(requireNotNull(first.last().choose).perform())
        assertEquals("Send", host.read(unique).answer?.label)
        val repeated = HeardAgainstRead(lines, listOf("Same", "Same"), audio = false, narrow = true)
        val page = host.read(repeated)
        val last = requireNotNull(page.document).radios.last()
        assertEquals("Line 3. Same", last.text)
        assertTrue(requireNotNull(last.choose).perform())
        val send = requireNotNull(host.read(repeated).answer)
        assertEquals("Send Line 3", send.label)
        assertTrue(send.perform())
        val armed = host.read(repeated)
        assertEquals("Confirm Line 3", armed.answer?.label)
        assertTrue(requireNotNull(armed.switch).perform())
        val note = host.read(repeated)
        assertNull(note.answer)
        assertNull(note.note.control)
        assertEquals(listOf("Same", "Same"), note.note.sentences)
        assertTrue(requireNotNull(note.switch).perform())
        assertEquals("Send Line 3", host.read(repeated).answer?.label)
        assertTrue(chosen.isEmpty())
    }

    @Test fun silentTranscriptStaysReadableAndStalePlaybackCannotToggleAudio() {
        val host = case(false)
        val silent = host.read(HeardAgainstRead(lines, notes, audio = false))
        assertNull(silent.note.control)
        assertFalse(silent.note.sample(true, 1))
        assertEquals(notes, silent.note.sentences)
        assertTrue(silent.note.highlighted.isEmpty())
        val question = HeardAgainstRead(lines, notes)
        val old = requireNotNull(host.read(question).note.control)
        assertTrue(question.playback(true, 7))
        assertFalse(old.perform())
        assertEquals("Pause", host.read(question).note.control?.label)
    }

    @Test fun restoredNoteDropsRetiredSamplesAndStartsFromTheRestoredPlaybackState() {
        val note = HeardAgainstRead(lines, notes, listOf(10L, 20L))
        var occurrence: Any? = Any()
        val reader = ForensicsA11y(words, false, speech::add) { occurrence }
        val host = CaseA11y(reader)
        fun read() = host.hearing(
            note, "Document", "Note", "Play", "Pause", { true }, chosen::add,
            playbackState = { if (it) "Playing" else "Paused" },
        ).note
        val old = read()
        assertTrue(old.sample(true, 10L))
        occurrence = Any()
        assertFalse(old.sample(false, 20L))
        val restored = read()
        assertEquals(listOf(0), restored.highlighted)
        assertTrue(speech.isEmpty())
        assertFalse(old.sample(true, 20L))
        assertTrue(note.highlighted(0))
        assertTrue(restored.sample(false, 10L))
        val paused = read()
        assertEquals(listOf("Paused"), speech)
        assertFalse(restored.sample(true, 20L))
        assertTrue(paused.sample(true, 20L))
        reader.cancel()
        assertFalse(paused.sample(false, 20L))
        val resumed = read()
        assertEquals(listOf(1), resumed.highlighted)
        assertEquals(listOf("Paused"), speech)
        occurrence = null
        assertFalse(resumed.sample(false, 0L))
        assertFalse(read().sample(false, 0L))
        assertTrue(note.playing)
        assertEquals(listOf("Paused"), speech)
    }

    @Test fun retiredHearingRefreshCannotSilenceTheNewViewsNextPlaybackTransition() {
        var remaining = 0
        lateinit var replace: () -> Unit
        val reader = ForensicsA11y(words, true, speech::add) {
            if (remaining > 0 && --remaining == 0) replace()
            Unit
        }
        val question = HeardAgainstRead(lines, notes, listOf(0L, 10L))
        val host = CaseA11y(reader)
        lateinit var page: CaseA11y.Hearing
        fun mount() = reader.Mount({
            host.hearing(question, "Document", "Note", "Play", "Pause", { true }, chosen::add) {
                if (it) "Playing" else "Paused"
            }
        }) { if (it != null) page = it }
        val old = mount()
        assertTrue(requireNotNull(page.document?.radios?.last()?.choose).perform())
        assertTrue(requireNotNull(page.answer).perform())
        val stale = page
        lateinit var fresh: ForensicsA11y.Mount<CaseA11y.Hearing>
        replace = {
            fresh = mount()
            assertEquals("Send 3", page.answer?.label)
            assertTrue(requireNotNull(page.answer).perform())
            page.note.redraw = fresh::refresh
            assertTrue(page.note.sample(true, 10L))
        }
        remaining = 2
        old.refresh()
        old.dismiss()
        assertEquals(0, remaining)
        assertFalse(stale.note.sample(false, 0L))
        assertFalse(requireNotNull(stale.answer).perform())
        assertEquals(listOf(1), page.note.highlighted)
        assertEquals(listOf("Final", "Playing"), speech)
        page.note.redraw = fresh::refresh
        assertTrue(page.note.sample(false, 10L))
        assertEquals(listOf("Final", "Playing", "Paused"), speech)
        assertEquals("Confirm 3", page.answer?.label)
        assertTrue(requireNotNull(page.answer).perform())
        assertEquals(listOf(3), chosen)
        fresh.dismiss()
    }

    @Test fun refreshingOrReplacingTheViewDuringPlaybackSpeechKeepsOnlyTheLiveTransition() {
        val reader = ForensicsA11y(words, true, speech::add)
        val host = CaseA11y(reader)
        val question = HeardAgainstRead(lines, notes, listOf(0L, 10L))
        lateinit var page: CaseA11y.Hearing
        var duringFormat: (() -> Unit)? = null
        fun mount() = reader.Mount({
            host.hearing(question, "Document", "Note", "Play", "Pause", { true }, chosen::add) {
                val interrupt = duringFormat
                duringFormat = null
                interrupt?.invoke()
                if (it) "Playing" else "Paused"
            }
        }) { if (it != null) page = it }
        var live = mount()
        assertTrue(requireNotNull(page.document?.radios?.last()?.choose).perform())
        assertTrue(requireNotNull(page.answer).perform())
        for (replace in listOf(true, false)) {
            for (playing in listOf(true, false)) {
                val old = page
                old.note.redraw = live::refresh
                duringFormat = { if (replace) live = mount() else live.refresh() }
                assertTrue(old.note.sample(playing, 10L))
                assertNull(duringFormat)
                assertFalse(old.note.sample(!playing, 0L))
                assertFalse(requireNotNull(old.answer).perform())
                assertEquals(if (playing) "Pause" else "Play", page.note.control?.label)
                assertTrue(requireNotNull(page.document).radios.last().selected)
                if (replace) {
                    assertEquals(listOf("Final"), speech)
                    assertEquals("Send 3", page.answer?.label)
                    assertTrue(requireNotNull(page.answer).perform())
                }
                assertEquals("Confirm 3", page.answer?.label)
            }
        }
        assertEquals(listOf("Final", "Playing", "Paused"), speech)
        assertTrue(requireNotNull(page.answer).perform())
        assertEquals(listOf(3), chosen)
        live.dismiss()
    }

    @Test fun redrawDuringTheFirstReadingOfARestoredNoteCannotAnnounceRetiredPlayback() {
        var preview = Any()
        var redraw: (() -> Unit)? = null
        val reader = ForensicsA11y(words, true, speech::add) { preview }
        val host = CaseA11y(reader) { number ->
            val refresh = redraw
            redraw = null
            refresh?.invoke()
            number.toString()
        }
        val question = HeardAgainstRead(lines, notes, listOf(0L, 10L))
        lateinit var page: CaseA11y.Hearing
        val live = reader.Mount({
            host.hearing(question, "Document", "Note", "Play", "Pause", { true }, chosen::add) {
                if (it) "Playing" else "Paused"
            }
        }) { if (it != null) page = it }
        assertTrue(requireNotNull(page.document?.radios?.last()?.choose).perform())
        for (restoring in listOf(true, false)) {
            for (playing in listOf(true, false)) {
                if (restoring) assertTrue(requireNotNull(page.answer).perform())
                val old = page
                assertTrue(old.note.sample(playing, 10L))
                if (restoring) preview = Any()
                redraw = live::refresh
                live.refresh()
                assertNull(redraw)
                assertFalse(old.note.sample(!playing, 0L))
                assertFalse(requireNotNull(old.answer).perform())
                assertTrue(requireNotNull(page.document).radios.last().selected)
                assertEquals(if (playing) "Pause" else "Play", page.note.control?.label)
                if (restoring) {
                    assertEquals(listOf("Final"), speech)
                    assertEquals("Send 3", page.answer?.label)
                } else {
                    assertEquals("Confirm 3", page.answer?.label)
                }
            }
            if (restoring) assertTrue(requireNotNull(page.answer).perform())
        }
        assertEquals(listOf("Final", "Playing", "Paused"), speech)
        assertTrue(requireNotNull(page.answer).perform())
        assertEquals(listOf(3), chosen)
        live.dismiss()
    }

    @Test fun attachingAfterAPlayerSampleRefreshesOnlyTheCurrentNote() {
        val host = case(false)
        val question = HeardAgainstRead(lines, notes, listOf(10L, 20L))
        var page = host.read(question)
        val first = page.note
        assertTrue(first.sample(true, 10L))
        assertTrue(first.sample(true, 20L))
        assertTrue(first.highlighted.isEmpty())
        first.redraw = { page = host.read(question) }
        assertEquals(listOf(1), page.note.highlighted)
        first.redraw = null
        val second = page.note
        assertTrue(second.sample(false, 20L))
        page = host.read(question)
        assertTrue(page.note.highlighted.isEmpty())
        second.redraw = { fail("retired view redrew") }
        assertFalse(second.sample(true, 10L))
        assertFalse(question.playing)
        assertTrue(speech.isEmpty())
    }

    @Test fun liveSamplesLeaveConfirmationUsableAndAnAcceptedAnswerRetiresPlayback() {
        val note = HeardAgainstRead(lines, notes, listOf(10L, 20L))
        val host = case(true)
        val first = host.read(note)
        assertTrue(requireNotNull(first.document?.radios?.last()?.choose).perform())
        assertFalse(first.note.sample(true, 20L))
        assertTrue(requireNotNull(host.read(note).answer).perform())
        val armed = host.read(note)
        assertFalse(armed.note.sample(true, -1L))
        assertTrue(armed.note.sample(true, 20L))
        assertTrue(note.highlighted(1))
        val confirm = requireNotNull(armed.answer)
        assertEquals("Confirm 3", confirm.label)
        assertTrue(confirm.perform())
        assertFalse(armed.note.sample(false, 10L))
        assertFalse(host.read(note).note.sample(false, 10L))
        assertTrue(note.playing)
        assertEquals(listOf(3), chosen)
    }

    @Test fun mergedListKeepsSourceNamesAndOnlyTheAnswerLaneHasControls() {
        val lanes = case(true).Lanes(LaneAnswer(model, answerOn = 0), sent::add)
        val page = lanes.read()
        assertEquals(listOf("B", "A", "B", "C", "A"), page.statements.map { it.source })
        assertEquals(listOf("5", "10–30", "10", "15", "30"), page.statements.map { it.time })
        assertEquals(listOf(0, 1, 0, 0, 1), page.statements.map { it.actions.size })
        assertNull(page.answer)
        val row = page.statements.single { it.text == "Span" }
        assertEquals("Select", row.actions.single().label)
        assertTrue(row.actions.single().perform())
        assertFalse(page.statements.last().actions.single().perform())
        assertEquals("Span", lanes.read().statements.single { it.selected }.text)
        assertTrue(requireNotNull(lanes.read().answer).perform())
        assertTrue(sent.isEmpty())
        val confirm = requireNotNull(lanes.read().answer)
        assertEquals("Confirm", confirm.label)
        assertTrue(confirm.perform())
        assertFalse(confirm.perform())
        assertNull(lanes.read().answer)
        assertEquals(listOf(ClockLanes.Row("a1")), sent)
        assertEquals(listOf("Final"), speech)
    }

    @Test fun onlyAllowedDotsCanStartAndFinishASpokenInterval() {
        val question = LaneAnswer(model, answerOn = 1, allowRow = false, allowTime = true)
        val lanes = case(true).Lanes(question, sent::add)
        val first = lanes.read()
        assertEquals(listOf(listOf("From"), emptyList(), listOf("From"), emptyList(), emptyList()),
            first.statements.map { row -> row.actions.map { it.label } })
        assertTrue(first.statements[2].actions.single().perform())
        val next = lanes.read()
        assertNull(next.answer)
        assertEquals(listOf("To", "To"), next.statements.flatMap { row -> row.actions.map { it.label } })
        assertTrue(next.statements.first().actions.single().perform())
        val ready = lanes.read()
        assertEquals(listOf("5", "10"), ready.statements.filter { it.selected }.map { it.time })
        assertTrue(requireNotNull(ready.answer).perform())
        assertTrue(sent.isEmpty())
        assertTrue(requireNotNull(lanes.read().answer).perform())
        assertEquals(listOf(ClockLanes.Time(5, 10)), sent)
        assertEquals(listOf("Final"), speech)
    }

    @Test fun axisAndSpeechUseTheSamePendingDotAndRejectStaleActions() {
        val question = LaneAnswer(model, allowTime = true)
        val lanes = case(false).Lanes(question, sent::add)
        val stale = lanes.read().statements.first().actions.single { it.label == "From" }
        assertTrue(question.tapDot(Hit(2, 0)))
        assertFalse(stale.perform())
        val page = lanes.read()
        assertEquals(listOf("Select"), page.statements[1].actions.map { it.label })
        assertTrue(page.statements.last().actions.single { it.label == "To" }.perform())
        assertTrue(requireNotNull(lanes.read().answer).perform())
        assertEquals(listOf(ClockLanes.Time(15, 30)), sent)
    }

    @Test fun aReplacedPreviewClearsTheSharedStartBeforeTheNextAxisOrSpokenEdit() {
        var preview: Any = listOf(1)
        val reader = ForensicsA11y(words, false, speech::add) { preview }
        val question = LaneAnswer(model, answerOn = 1, allowRow = false, allowTime = true)
        val lanes = CaseA11y(reader).Lanes(question, sent::add)
        assertTrue(lanes.read().statements.first().actions.single().perform())
        val old = lanes.read()
        val end = old.statements[2].actions.single()
        val staged = reader.stagedArrival()
        assertEquals("To", end.label)
        preview = listOf(1)
        assertFalse(staged("Retired"))
        assertFalse(end.perform())
        val restored = lanes.read()
        assertFalse(restored.statements.any { it.selected })
        assertEquals("From", restored.statements.first().actions.single().label)
        assertNull(question.first)
        assertTrue(question.tapDot(Hit(1, 0)))
        assertNull(question.answer)
        val next = lanes.read()
        assertTrue(reader.stagedArrival()("Staged"))
        assertTrue(next.statements.first().actions.single().perform())
        assertTrue(requireNotNull(lanes.read().answer).perform())
        assertEquals(listOf(ClockLanes.Time(5, 10)), sent)
        assertEquals(listOf("Staged"), speech)
    }

    @Test fun retiredSecondLookupCannotClearTheNewViewsFirstDot() {
        var preview = Any()
        var remaining = 0
        lateinit var replace: () -> Unit
        val reader = ForensicsA11y(words, true, speech::add) {
            val captured = preview
            if (remaining > 0 && --remaining == 0) replace()
            captured
        }
        val question = LaneAnswer(model, answerOn = 1, allowRow = false, allowTime = true)
        val lanes = CaseA11y(reader).Lanes(question, sent::add)
        var page: ForensicsA11y.Timeline? = null
        fun mount() = reader.Mount(lanes::read) { page = it }
        fun action(index: Int) = requireNotNull(page).statements[index].actions.single()
        val old = mount()
        assertTrue(action(0).perform())
        val staleTo = action(2)
        val staleSpeech = reader.stagedArrival()
        replace = {
            preview = Any()
            mount()
            assertEquals("From", action(0).label)
            assertTrue(action(0).perform())
        }
        remaining = 2
        old.refresh()
        assertEquals(0, remaining)
        old.dismiss()
        assertFalse(staleSpeech("Retired"))
        assertFalse(staleTo.perform())
        assertEquals(Hit(1, 1), question.first)
        assertEquals("To", action(2).label)
        assertTrue(action(2).perform())
        assertTrue(requireNotNull(page?.answer).perform())
        assertTrue(sent.isEmpty())
        assertTrue(requireNotNull(page?.answer).perform())
        assertEquals(listOf(ClockLanes.Time(5, 10)), sent)
        assertEquals(listOf("Final"), speech)
    }

    @Test fun aNewStartReplacesAnArmedRowAndAnInterruptionRetiresBoth() {
        val reader = ForensicsA11y(words, true, speech::add)
        val host = CaseA11y(reader)
        val question = LaneAnswer(model, answerOn = 1, allowTime = true)
        val lanes = host.Lanes(question, sent::add)
        assertTrue(lanes.read().statements.first().actions.single { it.label == "Select" }.perform())
        assertTrue(requireNotNull(lanes.read().answer).perform())
        val armed = requireNotNull(lanes.read().answer)
        assertTrue(question.tapDot(Hit(1, 0)))
        assertFalse(armed.perform())
        val pending = lanes.read()
        assertTrue(pending.statements[2].selected)
        assertNull(pending.answer)
        val end = pending.statements.first().actions.single { it.label == "To" }
        host.read(HeardAgainstRead(lines, notes))
        assertFalse(end.perform())
        val restored = lanes.read()
        assertNull(restored.answer)
        assertNull(question.first)
        assertTrue(restored.statements.first().actions.single { it.label == "From" }.perform())
        assertTrue(lanes.read().statements[2].actions.single { it.label == "To" }.perform())
        val completed = question.answer
        assertTrue(requireNotNull(lanes.read().answer).perform())
        assertTrue(sent.isEmpty())
        val confirm = requireNotNull(lanes.read().answer)
        reader.cancel()
        assertFalse(confirm.perform())
        val resumed = lanes.read()
        assertSame(completed, question.answer)
        assertEquals("Send", resumed.answer?.label)
        assertTrue(requireNotNull(resumed.answer).perform())
        assertTrue(sent.isEmpty())
        assertTrue(requireNotNull(lanes.read().answer).perform())
        assertEquals(listOf(ClockLanes.Time(5, 10)), sent)
        assertEquals(listOf("Final"), speech)
    }

    @Test fun duplicateSpeechRetainsTheExactSourceAndTargetOnRetry() {
        val lanes = case(false).Lanes(LaneAnswer(model), sent::add)
        val page = lanes.read()
        assertEquals(listOf(1, 1, 1, 0, 1), page.statements.map { it.actions.size })
        assertTrue(page.statements[2].actions.single().perform())
        assertTrue(requireNotNull(lanes.read().answer).perform())
        assertEquals(listOf(ClockLanes.Row("b2")), sent)
        assertTrue(speech.isEmpty())
    }

    @Test fun identicalLaneLabelsUseMergedPositionsAndRequireFreshConfirmationAfterCancel() {
        val clock = ClockModel(listOf(
            Lane("Record", listOf(Mark("Same", Span(10), "hidden-target"))),
            Lane("Record", listOf(
                Mark("Same", Span(10), "second"), Mark("Ligne 3. Same", Span(5), "first"),
                Mark("Same", Span(10), "last"),
            )),
        ))
        val reader = ForensicsA11y(words, true, speech::add)
        val lanes = CaseA11y(reader) { "Ligne $it" }.Lanes(LaneAnswer(clock, answerOn = 1), sent::add)
        val rows = lanes.read().statements
        assertEquals(listOf("Ligne 1. Ligne 3. Same", "Ligne 2. Same", "Ligne 3. Same", "Ligne 4. Same"),
            rows.map { it.text })
        assertEquals(listOf(1, 0, 1, 1), rows.map { it.actions.size })
        assertTrue(rows.single { it.text == "Ligne 4. Same" }.actions.single().perform())
        val send = requireNotNull(lanes.read().answer)
        assertEquals("Send Ligne 4", send.label)
        assertTrue(send.perform())
        val stale = requireNotNull(lanes.read().answer)
        reader.cancel()
        assertFalse(stale.perform())
        val resumed = lanes.read()
        assertEquals("Ligne 4. Same", resumed.statements.single { it.selected }.text)
        assertEquals("Send Ligne 4", resumed.answer?.label)
        assertTrue(requireNotNull(resumed.answer).perform())
        assertTrue(sent.isEmpty())
        val confirm = requireNotNull(lanes.read().answer)
        assertEquals("Confirm Ligne 4", confirm.label)
        assertTrue(confirm.perform())
        assertEquals(listOf(ClockLanes.Row("last")), sent)
    }

    @Test fun timeFormattingCollisionsDisambiguateBothEndsInChronologicalOrder() {
        val compact = ForensicsA11y.Lexicon(
            "From", "To", "Select", "Tie", "Untie", "Send", "Confirm", "Final",
            time = { "Morning" }, summary = { _, _ -> error("unexpected tie") },
        )
        val clock = ClockModel(listOf(Lane("Record", listOf(
            Mark("Same", Span(12), "a"), Mark("Same", Span(7), "b"),
        ))))
        val question = LaneAnswer(clock, allowRow = false, allowTime = true)
        val lanes = CaseA11y(ForensicsA11y(compact, true, speech::add)).Lanes(question, sent::add)
        val rows = lanes.read().statements
        assertEquals(listOf("1. Same", "2. Same"), rows.map { it.text })
        assertTrue(rows.last().actions.single().perform())
        assertTrue(lanes.read().statements.first().actions.single().perform())
        val send = requireNotNull(lanes.read().answer)
        assertEquals("Send 1, 2", send.label)
        assertTrue(send.perform())
        val confirm = requireNotNull(lanes.read().answer)
        assertEquals("Confirm 1, 2", confirm.label)
        assertTrue(confirm.perform())
        assertEquals(listOf(ClockLanes.Time(7, 12)), sent)
    }

    @Test fun cancellationDuringTheSecondLookupKeepsOnlyTheAllowedNumberedRow() {
        val clock = ClockModel(listOf(
            Lane("Record", listOf(Mark("Same", Span(5), "hidden-target"))),
            Lane("Record", listOf(Mark("Same", Span(5), "a"), Mark("Same", Span(5), "b"))),
        ))
        var remaining = 0
        lateinit var reader: ForensicsA11y
        reader = ForensicsA11y(words, true, speech::add) {
            if (remaining > 0 && --remaining == 0) reader.cancel()
            Unit
        }
        val lanes = CaseA11y(reader) { "Line $it" }.Lanes(LaneAnswer(clock, answerOn = 1), sent::add)
        var page: ForensicsA11y.Timeline? = null
        fun mount() = reader.Mount(lanes::read) { page = it }
        val old = mount()
        val rows = requireNotNull(page).statements
        assertTrue(rows.first().actions.isEmpty())
        assertTrue(rows.single { it.text == "Line 3. Same" }.actions.single().perform())
        assertTrue(requireNotNull(page?.answer).perform())
        val confirm = requireNotNull(page?.answer)
        assertEquals("Confirm Line 3", confirm.label)
        remaining = 2
        assertFalse(confirm.perform())
        assertEquals(0, remaining)
        assertNull(page)
        mount()
        old.dismiss()
        assertFalse(confirm.perform())
        assertTrue(sent.isEmpty())
        assertEquals("Line 3. Same", requireNotNull(page).statements.single { it.selected }.text)
        assertEquals("Send Line 3", page?.answer?.label)
        assertTrue(requireNotNull(page?.answer).perform())
        assertTrue(sent.isEmpty())
        assertTrue(requireNotNull(page?.answer).perform())
        assertEquals(listOf(ClockLanes.Row("b")), sent)
        assertEquals(listOf("Final"), speech)
    }

    @Test fun replacingTheViewDuringConfirmKeepsTheTargetButRetiresTheOldRoute() {
        val clock = ClockModel(listOf(
            Lane("Record", listOf(Mark("Same", Span(5), "hidden-target"))),
            Lane("Record", listOf(Mark("Same", Span(5), "a"), Mark("Same", Span(5), "b"))),
        ))
        val question = LaneAnswer(clock, answerOn = 1)
        var remaining = 0
        lateinit var replace: () -> Unit
        val reader = ForensicsA11y(words, true, speech::add) {
            if (remaining > 0 && --remaining == 0) replace()
            Unit
        }
        val before = CaseA11y(reader) { "Line $it" }.Lanes(question) { error("retired route") }
        val after = CaseA11y(reader) { "Ligne $it" }.Lanes(question, sent::add)
        var page: ForensicsA11y.Timeline? = null
        val old = reader.Mount(before::read) { page = it }
        replace = { reader.Mount(after::read) { page = it } }
        val rows = requireNotNull(page).statements
        assertTrue(rows.last().actions.single().perform())
        assertTrue(requireNotNull(page?.answer).perform())
        val confirm = requireNotNull(page?.answer)
        assertEquals("Confirm Line 3", confirm.label)
        val arrival = reader.stagedArrival()
        remaining = 2
        assertFalse(confirm.perform())
        assertEquals(0, remaining)
        old.dismiss()
        assertFalse(arrival("stale"))
        assertFalse(rows[1].actions.single().perform())
        val resumed = requireNotNull(page)
        assertTrue(resumed.statements.first().actions.isEmpty())
        assertEquals("Ligne 3. Same", resumed.statements.single { it.selected }.text)
        assertEquals("Send Ligne 3", resumed.answer?.label)
        assertTrue(requireNotNull(resumed.answer).perform())
        assertFalse(confirm.perform())
        assertTrue(sent.isEmpty())
        assertEquals("Confirm Ligne 3", page?.answer?.label)
        assertTrue(requireNotNull(page?.answer).perform())
        assertEquals(listOf(ClockLanes.Row("b")), sent)
        assertEquals(listOf("Final"), speech)
    }

    @Test fun duplicateReadingsUseTheReadersLocalizedPositionsUnlessOverridden() {
        val localized = ForensicsA11y.Lexicon(
            "From", "To", "Select", "Tie", "Untie", "Send", "Confirm", "Final",
            words.time, words.summary, lineNumber = { "Ligne $it" },
        )
        val reader = ForensicsA11y(localized, true, speech::add)
        val host = CaseA11y(reader)
        val clock = ClockModel(listOf(Lane("Record", listOf(
            Mark("Same", Span(5), "a"), Mark("Same", Span(5), "b"),
        ))))
        val lanes = host.Lanes(LaneAnswer(clock), sent::add)
        val rows = lanes.read().statements
        assertEquals(listOf("Ligne 1. Same", "Ligne 2. Same"), rows.map { it.text })
        assertTrue(rows.last().actions.single().perform())
        assertEquals("Send Ligne 2", lanes.read().answer?.label)
        val question = HeardAgainstRead(lines, notes)
        val radios = requireNotNull(host.read(question).document).radios
        assertEquals("Ligne 3. Same", radios.last().text)
        assertTrue(requireNotNull(radios.last().choose).perform())
        assertEquals("Send Ligne 3", host.read(question).answer?.label)
        reader.cancel()
        val override = CaseA11y(reader) { "Line $it" }
        assertEquals("Send Line 3", override.read(question).answer?.label)
    }

    @Test fun repeatedLocalizedNumbersCannotMakeDifferentLaneAnswersSoundIdentical() {
        val clock = ClockModel(listOf(Lane("Record", listOf(
            Mark("Same", Span(7), "a"), Mark("Same", Span(7), "b"),
        ))))
        val reader = ForensicsA11y(words, true, speech::add)
        val lanes = CaseA11y(reader) { "Line" }.Lanes(LaneAnswer(clock), sent::add)
        val rows = lanes.read().statements
        assertEquals(listOf("1. Same", "2. Same"), rows.map { it.text })
        assertTrue(rows.last().actions.single().perform())
        val send = requireNotNull(lanes.read().answer)
        assertEquals("Send 2", send.label)
        assertTrue(send.perform())
        val confirm = requireNotNull(lanes.read().answer)
        assertEquals("Confirm 2", confirm.label)
        assertTrue(confirm.perform())
        assertEquals(listOf(ClockLanes.Row("b")), sent)
    }

    @Test fun aBlankDocumentPositionUsesDistinctNumbersForEveryLineAndItsConfirmation() {
        val reader = ForensicsA11y(words, true, speech::add)
        val host = CaseA11y(reader) { if (it == 3) " " else "Line $it" }
        val question = HeardAgainstRead(lines, notes)
        val rows = requireNotNull(host.read(question).document).radios
        assertEquals(listOf("1. Same", "2. Other", "3. Same"), rows.map { it.text })
        assertTrue(requireNotNull(rows.last().choose).perform())
        val send = requireNotNull(host.read(question).answer)
        assertEquals("Send 3", send.label)
        assertTrue(send.perform())
        val confirm = requireNotNull(host.read(question).answer)
        assertEquals("Confirm 3", confirm.label)
        assertTrue(confirm.perform())
        assertEquals(listOf(3), chosen)
    }

    @Test fun axisEditAndReturnToTheSameRowCannotInheritSpokenConfirmation() {
        val question = LaneAnswer(model, answerOn = 1)
        val lanes = case(true).Lanes(question, sent::add)
        assertTrue(lanes.read().statements.first().actions.single().perform())
        assertTrue(requireNotNull(lanes.read().answer).perform())
        val old = requireNotNull(lanes.read().answer)
        assertTrue(question.pickRow(Hit(1, 0)))
        assertTrue(question.pickRow(Hit(1, 1)))
        assertFalse(old.perform())
        assertEquals("Send", lanes.read().answer?.label)
        assertTrue(requireNotNull(lanes.read().answer).perform())
        assertTrue(sent.isEmpty())
        assertTrue(requireNotNull(lanes.read().answer).perform())
        assertEquals(listOf(ClockLanes.Row("b1")), sent)
        assertEquals(listOf("Final"), speech)
    }

    private val cards = ExhibitTray(listOf("A", "B", "C"))
    private val question = CaseBoard("Asker", "Demand", cards)
    private val host by lazy { case(true) }
    private val boardWords = CaseA11y.BoardWords("Open", "Place next", "Move earlier", "Move later", "Return") {
        action, order -> action + " " + order.joinToString(", ")
    }
    private val opened = mutableListOf<String>()
    private val submitted = mutableListOf<List<String>>()
    private var pending: Removal? = null

    private fun board() = host.board(
        question, boardWords, { it }, opened::add, { _, ticket -> pending = ticket }, { submitted.add(it.items) },
    )

    private fun exhibit(name: String, action: String) {
        val row = board().exhibits.single { it.name == name }
        assertTrue(row.actions.single { it.label == action }.perform())
    }

    @Test fun placeReadReorderAndCommitTheSpokenSequenceThroughActionsOnly() {
        assertEquals("Asker", board().asker)
        assertEquals("Demand", board().demand)
        assertNull(board().commit)
        exhibit("B", "Open")
        assertEquals(listOf("B"), opened)
        assertNull(board().commit)
        exhibit("B", "Place next")
        assertEquals("Send B", board().commit?.label)
        exhibit("C", "Place next")
        exhibit("A", "Place next")
        exhibit("A", "Move earlier")
        exhibit("B", "Move later")
        assertEquals(listOf(1, 2, 3), board().exhibits.map { it.slot })
        assertEquals("Send A, B, C", board().commit?.label)
        assertTrue(requireNotNull(board().commit).perform())
        assertTrue(submitted.isEmpty())
        val confirm = requireNotNull(board().commit)
        assertEquals("Confirm A, B, C", confirm.label)
        assertTrue(confirm.perform())
        assertFalse(confirm.perform())
        assertEquals(listOf(listOf("A", "B", "C")), submitted)
        assertEquals(listOf("Final"), speech)
    }

    @Test fun equalExhibitsKeepTheirSpokenNumbersWhenPlacedAndMovedBeforeConfirmation() {
        val tray = ExhibitTray(listOf("A", "B", "C", "D"))
        val board = CaseBoard("Ask", "Order", tray)
        val reader = ForensicsA11y(words, true, speech::add)
        val host = CaseA11y(reader) { "Card $it" }
        val names = mapOf("A" to "Paper", "B" to "Card 1. Paper", "C" to "Paper", "D" to "Seal")
        fun read() = host.board(
            board, boardWords, names::getValue, opened::add, { _, ticket -> pending = ticket },
        ) { submitted.add(it.items) }
        fun press(label: String, action: String) {
            val card = read().exhibits.single { it.name == label }
            assertTrue(card.actions.single { it.label == action }.perform())
        }
        val labels = listOf("Card 1. Paper", "Card 2. Card 1. Paper", "Card 3. Paper", "Card 4. Seal")
        assertEquals(labels, read().exhibits.map { it.name })
        press(labels[2], "Open")
        assertEquals(listOf("C"), opened)
        for (index in listOf(2, 0, 3, 1)) press(labels[index], "Place next")
        assertEquals("Send Card 3. Paper, Card 1. Paper, Card 4. Seal, Card 2. Card 1. Paper", read().commit?.label)
        assertTrue(requireNotNull(read().commit).perform())
        val armed = read()
        val focused = armed.exhibits.first()
        val stale = focused.actions.single { it.label == "Return" }
        assertTrue(focused.actions.single { it.label == "Move later" }.perform())
        assertFalse(stale.perform())
        assertNull(pending)
        assertFalse(requireNotNull(armed.commit).perform())
        val moved = read().exhibits.single { it.focusKey == focused.focusKey }
        assertEquals(labels[2], moved.name)
        assertEquals(2, moved.slot)
        assertFalse(stale.perform())
        val order = "Card 1. Paper, Card 3. Paper, Card 4. Seal, Card 2. Card 1. Paper"
        val send = requireNotNull(read().commit)
        assertEquals("Send $order", send.label)
        assertTrue(send.perform())
        assertTrue(submitted.isEmpty())
        val confirm = requireNotNull(read().commit)
        assertEquals("Confirm $order", confirm.label)
        assertTrue(confirm.perform())
        assertEquals(listOf(listOf("A", "C", "D", "B")), submitted)
    }

    @Test fun aReturnedExhibitKeepsItsNumberEvenWithAnAmbiguousLocalizedFormatter() {
        val reader = ForensicsA11y(words, true, speech::add)
        val host = CaseA11y(reader) { "Card" }
        fun read() = host.board(
            question, boardWords, { if (it == "B") "Paper 1" else "Paper" }, opened::add,
            { _, ticket -> pending = ticket },
        ) { submitted.add(it.items) }
        val labels = listOf("1. Paper", "2. Paper 1", "3. Paper")
        val tray = read().exhibits
        assertEquals(labels, tray.map { it.name })
        assertTrue(tray.last().actions.single { it.label == "Place next" }.perform())
        assertEquals("Send 3. Paper", read().commit?.label)
        assertTrue(read().exhibits.first().actions.single { it.label == "Return" }.perform())
        assertTrue(read().exhibits.isEmpty())
        assertTrue(question.settle(requireNotNull(pending), true))
        assertEquals(labels, read().exhibits.map { it.name })
        assertTrue(read().exhibits.first().actions.single { it.label == "Place next" }.perform())
        assertEquals("Send 1. Paper", read().commit?.label)
    }

    @Test fun returningAnExhibitWaitsForTheOriginalWriterAndRetiresTheOldConfirmation() {
        for (item in listOf("C", "B", "A")) exhibit(item, "Place next")
        assertTrue(requireNotNull(board().commit).perform())
        val stale = requireNotNull(board().commit)
        exhibit("B", "Return")
        assertFalse(stale.perform())
        assertNull(board().commit)
        assertFalse(question.settle(Removal(), true))
        assertNull(board().commit)
        assertTrue(question.settle(requireNotNull(pending), true))
        assertEquals(listOf(1, 2, null), board().exhibits.map { it.slot })
        assertEquals("Send C, A", board().commit?.label)
        assertTrue(requireNotNull(board().commit).perform())
        assertTrue(submitted.isEmpty())
        assertTrue(requireNotNull(board().commit).perform())
        assertEquals(listOf(listOf("C", "A")), submitted)
    }

    @Test fun equalBoardReplacementRequiresFreshConfirmation() {
        exhibit("A", "Place next")
        assertTrue(requireNotNull(board().commit).perform())
        val stale = requireNotNull(board().commit)
        assertTrue(question.replace(cards))
        assertFalse(stale.perform())
        assertEquals("Send A", board().commit?.label)
        assertTrue(requireNotNull(board().commit).perform())
        assertTrue(submitted.isEmpty())
        assertTrue(requireNotNull(board().commit).perform())
        assertEquals(listOf(listOf("A")), submitted)
    }

    @Test fun changedBoardDuringPreviewLookupCannotReturnOrMoveAnExhibit() {
        var interrupt: (() -> Unit)? = null
        val preview = Any()
        val reader = ForensicsA11y(words, true, speech::add) {
            val next = interrupt
            interrupt = null
            next?.invoke()
            preview
        }
        val host = CaseA11y(reader)
        fun read() = host.board(
            question, boardWords, { it }, opened::add, { _, ticket -> pending = ticket }, { submitted.add(it.items) },
        )
        assertTrue(question.place("A"))
        assertTrue(question.place("B"))
        val earlier = read().exhibits[1].actions.single { it.label == "Move earlier" }
        interrupt = { assertTrue(question.move(1, 0)) }
        assertFalse(earlier.perform())
        assertEquals(listOf("B", "A"), question.slots)
        val remove = read().exhibits.first().actions.single { it.label == "Return" }
        interrupt = { assertTrue(question.replace(cards)) }
        assertFalse(remove.perform())
        assertNull(pending)
        assertEquals(listOf("B", "A"), question.slots)
        assertTrue(read().exhibits.first().actions.single { it.label == "Return" }.perform())
        assertTrue(question.settle(requireNotNull(pending), true))
        assertEquals(listOf("A"), question.slots)
    }

    @Test fun changingTheViewCannotAcknowledgeOrReplaceAnExhibitReturn() {
        val reader = ForensicsA11y(words, true, speech::add)
        val host = CaseA11y(reader)
        fun read() = host.board(
            question, boardWords, { it }, opened::add, { _, ticket -> pending = ticket }, { submitted.add(it.items) },
        )
        assertTrue(question.place("B"))
        assertTrue(question.place("A"))
        assertTrue(requireNotNull(read().commit).perform())
        val armed = read()
        val staged = reader.stagedArrival()
        assertTrue(armed.exhibits.first().actions.single { it.label == "Return" }.perform())
        val ticket = requireNotNull(pending)
        reader.cancel()
        assertFalse(staged("Old"))
        assertFalse(requireNotNull(armed.commit).perform())
        assertTrue(read().exhibits.isEmpty())
        assertFalse(question.settle(Removal(), true))
        assertFalse(question.depart())
        assertNull(read().commit)
        assertTrue(question.settle(ticket, false))
        assertFalse(question.settle(ticket, true))
        val restored = read()
        assertEquals("Send B, A", restored.commit?.label)
        assertTrue(reader.stagedArrival()("Staged"))
        assertTrue(requireNotNull(restored.commit).perform())
        assertTrue(submitted.isEmpty())
        assertTrue(requireNotNull(read().commit).perform())
        assertEquals(listOf(listOf("B", "A")), submitted)
        assertEquals(listOf("Final", "Staged"), speech)
    }

    @Test fun eachVisibleYearHeadsItsOriginalRowsAndDayOnlyComesLast() {
        val first = Row(Source.INFO, "Source", "Same", 1)
        val next = Row(Source.PAPER_LINE, "Source", "Same", 2)
        val peer = Row(Source.MESSAGE, "Source", "Same", 3)
        val last = Row(Source.PIN, "Source", "Same", 4)
        val bare = Row(Source.INFO, "Source", "Same", 5)
        val search = DaySearch(listOf(
            DayHit(7, 2, 2023, last), DayHit(7, 2, 2021, next), DayHit(7, null, null, bare),
            DayHit(7, 2, 2021, peer), DayHit(7, 2, 2019, first),
        ))
        val groups = search.groups(7, 2)
        val sections = case(false).daySearch(search, "Without year") { "Year $it" }
        assertEquals(listOf("Year 2019", "Year 2021", "Year 2023", "Without year"), sections.map { it.heading })
        assertEquals(listOf(1, 2, 1, 1), sections.map { it.rows.size })
        groups.forEachIndexed { index, group ->
            assertSame(group, sections[index].group)
            group.rows.forEachIndexed { row, shown -> assertSame(shown, sections[index].rows[row]) }
        }
        assertTrue(speech.isEmpty())
        sections.forEach { assertTrue(it.speakHeading()) }
        assertEquals(sections.map { it.heading }, speech)
    }

    @Test fun headingsRetireBeforeReadingNewVisibilityEvenWhenTheSameRowsReturn() {
        val shown = Row(Source.PIN, "Source", "Same", 1)
        val hits = listOf(DayHit(7, 2, 2021, shown), DayHit(8, 2, 2021, shown))
        val search = DaySearch(hits)
        val host = case(false)
        fun read() = host.daySearch(search, "Day only") { "Year $it" }
        search.groups(7, 2)
        val first = read().single()
        search.groups(8, 2)
        assertFalse(first.speakHeading())
        val next = read().single()
        assertTrue(search.replace {
            assertFalse(next.speakHeading())
            assertTrue(read().isEmpty())
            hits
        })
        search.groups(8, 2)
        val live = read().single()
        assertFalse(next.speakHeading())
        assertFalse(next.action("Open", 8, 2, shown) { error("retired row") }.perform())
        assertTrue(live.speakHeading())
        assertTrue(live.action("Open", 8, 2, live.rows.single()) { it == 1 }.perform())
        assertEquals(listOf("Year 2021"), speech)
    }

    @Test fun switchingYearsDuringTheLastVisibilityCheckSilencesTheOldHeading() {
        val row = Row(Source.PIN, "Source", "Same", 1)
        val search = DaySearch(listOf(DayHit(31, 12, 1999, row), DayHit(1, 1, 2000, row)))
        search.groups(31, 12)
        var rollover = false
        var afterPreview = false
        val host = CaseA11y(ForensicsA11y(words, false, speech::add) {
            afterPreview = rollover
            Unit
        })
        val old = host.daySearch(search, "Day only", active = {
            if (afterPreview) search.groups(1, 1)
            true
        }) { "Year $it" }.single()
        rollover = true
        assertFalse(old.speakHeading())
        assertTrue(speech.isEmpty())
        assertFalse(old.action("Open", 31, 12, row, chosen::add).perform())
        val fresh = host.daySearch(search, "Day only") { "Year $it" }.single()
        assertTrue(fresh.speakHeading())
        assertEquals(listOf("Year 2000"), speech)
        assertTrue(fresh.action("Open", 1, 1, row, chosen::add).perform())
        assertEquals(listOf(1), chosen)
    }

    @Test fun emptyPreviewRetiresActionsEvenWhenTheSameSearchSurvivesReaderRestart() {
        val row = Row(Source.INFO, "Source", "Text", 7)
        val search = DaySearch(listOf(DayHit(7, 2, 2021, row)))
        val group = search.groups(7, 2).single()
        var preview: Any? = Any()
        val reader = ForensicsA11y(words, false, speech::add) { preview }
        val host = CaseA11y(reader)
        fun read() = host.daySearch(search, "Day only") { "Year $it" }.single()
        val old = read()
        val open = old.action("Open", 7, 2, row, chosen::add)
        preview = null
        assertFalse(open.perform())
        assertTrue(host.daySearch(search, "Day only") { error("retired year") }.isEmpty())
        preview = Any()
        val rebound = read()
        val pin = rebound.action("Pin", 7, 2, row, chosen::add)
        reader.depart()
        assertFalse(pin.perform())
        assertFalse(rebound.speakHeading())
        val restarted = case(false).daySearch(search, "Day only") { "Year $it" }.single()
        assertSame(group, restarted.group)
        assertTrue(restarted.speakHeading())
        val answer = restarted.action("Answer", 7, 2, row, chosen::add)
        assertTrue(answer.perform())
        assertFalse(answer.perform())
        assertEquals(listOf(7), chosen)
        assertEquals(listOf("Year 2021"), speech)
    }

    @Test fun emptyRollbackDuringHeadingFormattingDiscardsAllSections() {
        val row = Row(Source.MESSAGE, "Source", "Text", 1)
        val search = DaySearch(listOf(DayHit(7, 2, 2021, row), DayHit(7, 2, null, row)))
        search.groups(7, 2)
        val sections = case(false).daySearch(search, "Day only") {
            assertTrue(search.replace { emptyList() })
            "Year $it"
        }
        assertTrue(sections.isEmpty())
        assertTrue(search.displayed.isEmpty())
        assertTrue(speech.isEmpty())
    }

    @Test fun panelRequiresOneCompleteOrderedPageBeforeAndAfterBinding() {
        val row = Row(Source.MESSAGE, "Source", "Text", 1)
        val search = DaySearch(listOf(DayHit(7, 2, 2021, row), DayHit(7, 2, null, row)))
        search.groups(7, 2)
        val sections = host.daySearch(search, "Day only") { "Year $it" }
        val peer = case(false).daySearch(search, "Day only") { "Year $it" }
        val first = sections.first()
        for (bad in listOf(sections.reversed(), sections.take(1), listOf(first, first), listOf(first, peer.last()))) {
            assertTrue(host.dayPanel(bad, 7, 2) { error("mixed page") }.isEmpty())
        }
        val changed = sections.toMutableList()
        assertTrue(host.dayPanel(changed, 7, 2) {
            changed[1] = peer.last()
            emptyList()
        }.isEmpty())
        assertEquals(2, host.dayPanel(sections, 7, 2) { emptyList() }.size)
    }

    @Test fun rollbackWhileBindingActionsDiscardsThePanelAndStopsReadingRetiredRows() {
        val row = Row(Source.MESSAGE, "Source", "Text", 1)
        val search = DaySearch(listOf(DayHit(7, 2, 2021, row), DayHit(7, 2, null, row)))
        search.groups(7, 2)
        val sections = host.daySearch(search, "Day only") { "Year $it" }
        var reads = 0
        val panel = host.dayPanel(sections, 7, 2) {
            reads++
            assertTrue(search.replace { emptyList() })
            listOf(CaseA11y.DayAction("Open", chosen::add))
        }
        assertTrue(panel.isEmpty())
        assertEquals(1, reads)
        assertFalse(sections.first().speakHeading())
        assertTrue(chosen.isEmpty())
    }

    @Test fun aYearlessDateUsesOnlyTheLocalizedHeadingAndAbsentDatesHaveNone() {
        val row = Row(Source.MESSAGE, "Source", "Text", 1)
        val search = DaySearch(listOf(DayHit(7, 2, null, row)))
        fun read(month: Int): List<CaseA11y.DaySection<Int>> {
            search.groups(7, month)
            return host.daySearch(search, "Day only") { error("Invented year") }
        }
        assertEquals("Day only", read(2).single().heading)
        assertTrue(read(3).isEmpty())
    }

    @Test fun replacingThePreviewRetiresLaneActionsAndHeadingsEvenWhenTheModelsAreReused() {
        var preview = Any()
        val host = CaseA11y(ForensicsA11y(words, true, speech::add) { preview })
        val lanes = host.Lanes(LaneAnswer(model, answerOn = 1), sent::add)
        val first = lanes.read().statements.first().actions.single()
        preview = Any()
        assertFalse(first.perform())
        assertTrue(lanes.read().statements.first().actions.single().perform())
        assertTrue(requireNotNull(lanes.read().answer).perform())
        val confirm = requireNotNull(lanes.read().answer)
        preview = Any()
        assertFalse(confirm.perform())
        assertEquals("Send", lanes.read().answer?.label)
        assertTrue(sent.isEmpty())

        val row = Row(Source.MESSAGE, "Source", "Text", 1)
        val search = DaySearch(listOf(DayHit(7, 2, 2021, row)))
        search.groups(7, 2)
        fun section() = host.daySearch(search, "Day only") { "Year $it" }.single()
        val old = section()
        preview = Any()
        assertFalse(old.speakHeading())
        val current = section()
        assertSame(old.group, current.group)
        assertTrue(current.speakHeading())
        assertEquals(listOf("Final", "Year 2021"), speech)
    }

    @Test fun enteringEvenAnEmptySearchRetiresConfirmationAndPreservesTheBoard() {
        exhibit("A", "Place next")
        assertTrue(requireNotNull(board().commit).perform())
        val old = requireNotNull(board().commit)
        assertTrue(host.daySearch(DaySearch<Int>(emptyList()), "Day only") { it.toString() }.isEmpty())
        assertFalse(old.perform())
        assertEquals("Send A", board().commit?.label)
        assertTrue(submitted.isEmpty())
    }
}
