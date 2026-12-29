package studio.apps.recorder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.recorder.play.Playback
import studio.apps.recorder.play.RecordingView
import studio.apps.recorder.play.RecordingView.Action
import studio.apps.recorder.play.RecordingView.Entry
import studio.apps.recorder.play.RecordingView.MessageTarget
import studio.apps.recorder.play.RecordingView.Request
import studio.apps.recorder.play.RecordingView.Question
import studio.apps.recorder.play.RecordingView.Selection
import studio.apps.recorder.play.Scrubber
import studio.engine.query.RecordingRow
import studio.kernel.ContactId
import studio.kernel.ThreadId

class RecordingViewTest {
    private val issued = mutableListOf<Request>()
    private var question: Question? = null
    private val thread = ThreadId("thread-a")

    private fun line(number: Int, offset: Long) = Entry(
        RecordingRow(offset, ContactId("a"), "line-$number", false),
        MessageTarget(thread, "message-$number"),
    )

    private val rows = mutableListOf(
        line(1, 100), line(2, 250), Entry(RecordingRow.notification(300), null),
        line(3, 400), line(4, 500), line(5, 780),
    )
    private val view = RecordingView(rows, 1_000, { question }, issued::add)

    @Test
    fun fifthCaptionSeeksAndAnswersTheOpenSearchWithItsMessage() {
        question = Question("search-1")
        val fifth = view.rows.indexOf(view.rows.filter { it.selectable }[4])
        view.tap(fifth)
        assertEquals(780L, view.scrubber.positionMs)
        assertEquals(view.rows[fifth], view.highlighted)
        assertTrue(issued.isEmpty())
        val menu = assertNotNull(view.longPress(fifth))
        assertEquals(listOf("Save as evidence", "Use as answer"), menu.actions.map { it.label })
        menu.choose(Action.ANSWER)
        menu.choose(Action.ANSWER)
        assertEquals<Request>(Request.Answer("search-1", MessageTarget(thread, "message-5")), issued.single())
    }

    @Test
    fun saveWorksWithoutAQuestionAndAnOldMenuCannotAnswerANewQuestion() {
        val menu = assertNotNull(view.longPress(0))
        assertEquals(listOf(Action.SAVE), menu.actions)
        menu.choose(Action.ANSWER)
        assertTrue(issued.isEmpty())
        menu.choose(Action.SAVE)
        question = Question("search-1")
        val old = assertNotNull(view.longPress(1))
        question = Question("search-2")
        old.choose(Action.ANSWER)
        assertEquals<Request>(Request.Save(MessageTarget(thread, "message-1")), issued.single())
    }

    @Test
    fun arrivalHasNoTickHighlightSeekOrMenu() {
        question = Question("search-1")
        rows.clear()
        assertEquals("a notification arrived", view.rows[2].text)
        assertFalse(view.rows[2].selectable)
        assertEquals(300L, view.rows[2].offsetMs)
        assertEquals(listOf(100L, 250L, 400L, 500L, 780L), view.scrubber.ticksMs)
        view.scrubber.seek(310)
        view.tap(2)
        assertEquals(310L, view.scrubber.positionMs)
        assertEquals("line-2", view.highlighted?.text)
        assertNull(view.longPress(2))
        assertTrue(issued.isEmpty())
    }

    @Test
    fun silentPlaybackUsesElapsedTimeAndWrittenTailThenReplays() {
        assertEquals("no audio kept", view.audioNote)
        val bar = view.scrubber
        assertNull(view.highlighted)
        bar.play()
        bar.advanceBy(499)
        assertEquals("line-3", view.highlighted?.text)
        bar.advanceBy(1)
        assertEquals(500L, bar.positionMs)
        assertEquals("line-4", view.highlighted?.text)
        bar.pause()
        bar.advanceBy(100)
        assertEquals(500L, bar.positionMs)
        bar.play()
        bar.advanceBy(400)
        assertTrue(bar.playing)
        assertEquals("line-5", view.highlighted?.text)
        bar.advanceBy(Long.MAX_VALUE)
        assertFalse(bar.playing)
        assertEquals(1_000L, bar.positionMs)
        bar.play()
        assertEquals(0L, bar.positionMs)
        assertNull(view.highlighted)
    }

    @Test
    fun pauseSettlesTheGapSinceTheLastFrameAndResumeSkipsTimeAway() {
        var now = 10_000L
        val timed = RecordingView(rows, 1_000, { null }, issued::add, clockMs = { now })
        val bar = timed.scrubber
        bar.play()
        now += 99
        bar.frame()
        assertNull(timed.highlighted)
        now += 151
        bar.pause()
        assertEquals(250L, bar.positionMs)
        assertEquals("line-2", timed.highlighted?.text)
        now += 60_000
        bar.frame()
        bar.play()
        now += 50
        bar.play()
        now += 100
        bar.frame()
        assertEquals(400L, bar.positionMs)
        assertEquals("line-3", timed.highlighted?.text)
        assertTrue(issued.isEmpty())
    }

    @Test
    fun seekRebasesOnInputTimeAndAnUnobservedEndWinsATie() {
        var now = 0L
        val timed = RecordingView(rows, 1_000, { null }, issued::add, clockMs = { now })
        val bar = timed.scrubber
        bar.play()
        now = 400
        timed.tap(5)
        assertEquals(780L, bar.positionMs)
        now = 401
        bar.frame()
        assertEquals(781L, bar.positionMs)
        now = 620
        timed.tap(0)
        assertFalse(bar.playing)
        assertEquals(100L, bar.positionMs)
        now = 10_000
        bar.frame()
        assertEquals(100L, bar.positionMs)
        bar.play()
        now += 900
        bar.frame()
        assertFalse(bar.playing)
        assertEquals(1_000L, bar.positionMs)
        bar.play()
        assertEquals(0L, bar.positionMs)
        assertNull(timed.highlighted)
    }

    @Test
    fun repeatedOrOlderSamplesCannotSpendTheSameIntervalTwice() {
        var now = 5L
        val bar = Scrubber(Long.MAX_VALUE, listOf(10)) { now }
        bar.play()
        now = 15
        bar.frame()
        bar.frame()
        now = 12
        bar.frame()
        now = 16
        bar.frame()
        assertEquals(11L, bar.positionMs)
        bar.seek(Long.MAX_VALUE - 1)
        now = Long.MAX_VALUE
        bar.frame()
        assertEquals(Long.MAX_VALUE, bar.positionMs)
        assertFalse(bar.playing)
    }

    @Test
    fun oneOpeningHasOnlyOneClockAndRetiredCallbacksNeverReadItAgain() {
        var reads = 0L
        val bar = Scrubber(1_000, view.scrubber.ticksMs) { ++reads }
        fun open() = RecordingView(rows, 1_000, { null }, issued::add, bar)
        assertFailsWith<IllegalArgumentException> {
            RecordingView(rows, 1_000, { null }, issued::add, bar, clockMs = { 0 })
        }
        val timed = open()
        assertFailsWith<IllegalStateException> { open() }
        bar.play()
        assertFailsWith<IllegalStateException> { bar.advanceBy(100) }
        bar.frame()
        timed.close()
        bar.frame()
        bar.play()
        bar.pause()
        timed.tap(0)
        assertEquals(2L, reads)
        assertEquals(1L, bar.positionMs)
        assertFalse(bar.playing)
    }

    @Test
    fun coincidentTicksPreserveBothTargetsAndHighlightJustTheLastLine() {
        val duplicate = RecordingView(listOf(line(1, 10), line(2, 10)), 20, { null }, issued::add)
        duplicate.tap(0)
        assertEquals(listOf(10L, 10L), duplicate.scrubber.ticksMs)
        assertEquals("line-2", duplicate.highlighted?.text)
        assertNotNull(duplicate.longPress(0)).choose(Action.SAVE)
        assertEquals<Request>(Request.Save(MessageTarget(thread, "message-1")), issued.single())
    }

    @Test
    fun invalidIdentityOrTimingCannotMakeAMarkerActionable() {
        assertFailsWith<IllegalArgumentException> { Entry(RecordingRow.notification(10), rows.first().target) }
        assertFailsWith<IllegalArgumentException> { Entry(rows.first().row, null) }
        assertFailsWith<IllegalArgumentException> { RecordingView(rows, 779, { null }, issued::add) }
        assertFailsWith<IllegalArgumentException> { Scrubber(500, listOf(200, 100)) }
        val empty = Scrubber(0, emptyList())
        empty.play()
        empty.seek(10)
        assertFalse(empty.playing)
        assertEquals(0L, empty.positionMs)
        assertNull(empty.activeTick)
    }

    @Test
    fun reopeningTheSameSearchDoesNotReviveAnOldAnswer() {
        question = Question("q")
        val old = assertNotNull(view.longPress(1))
        question = Question("q")
        old.choose(Action.ANSWER)
        assertTrue(issued.isEmpty())
        assertNotNull(view.longPress(1)).choose(Action.ANSWER)
        assertEquals<Request>(Request.Answer("q", MessageTarget(thread, "message-2")), issued.single())
    }

    @Test
    fun departureInvalidatesQueuedControls() {
        val menu = assertNotNull(view.longPress(1))
        view.scrubber.play()
        view.scrubber.advanceBy(300)
        view.close()
        view.close()
        view.tap(0)
        view.scrubber.play()
        view.scrubber.advanceBy(100)
        menu.choose(Action.SAVE)
        assertTrue(issued.isEmpty())
        assertNull(view.longPress(0))
        assertFalse(view.scrubber.playing)
        assertEquals(300L, view.scrubber.positionMs)
    }

    @Test
    fun closingDuringQuestionLookupCannotInstallAMenuAfterDisposal() {
        lateinit var departing: RecordingView
        departing = RecordingView(rows, 1_000, {
            departing.close()
            Question("q")
        }, issued::add)
        assertNull(departing.longPress(0))
        assertTrue(issued.isEmpty())
    }

    @Test
    fun retiringTheTransportInvalidatesQueuedActionsBeforeViewDisposal() {
        question = Question("q")
        val pending = assertNotNull(view.longPress(0))
        view.scrubber.close()
        pending.choose(Action.ANSWER)
        assertNull(view.longPress(0))
        assertTrue(issued.isEmpty())
        view.close()
    }

    @Test
    fun twoOldCopiesCannotReplayALostAnswerOrRestoreAnOldMenu() {
        val first = line(1, 250)
        val tied = Entry(first.row, MessageTarget(thread, "other"))
        val entries = mutableListOf(Entry(RecordingRow.notification(250), null), first, tied)
        question = Question("search")
        val owner = Selection("take-1", entries, 1_000, { question }) {
            issued += it
            if (issued.size == 1) error("lost reply")
        }
        entries.clear()
        val start = assertNotNull(owner.replace())
        start.tap(1)
        val old = assertNotNull(start.longPress(2))
        val saved = assertNotNull(owner.save(start))
        val copies = listOf(saved.copy(), saved.copy())
        val next = assertNotNull(owner.replace(saved))
        val pending = assertNotNull(next.longPress(1))
        assertFailsWith<IllegalStateException> { pending.choose(Action.ANSWER) }
        for (copy in copies) {
            val restored = assertNotNull(owner.replace(copy))
            assertFalse(restored.scrubber.playing)
            assertEquals(250L, restored.scrubber.positionMs)
            assertEquals(first, restored.selected)
            assertEquals(tied, restored.highlighted)
            assertNull(restored.longPress(0))
            old.choose(Action.SAVE)
            pending.choose(Action.ANSWER)
            assertNull(next.longPress(1))
            val menu = assertNotNull(restored.longPress(1))
            assertEquals(listOf(Action.SAVE), menu.actions)
            menu.choose(Action.ANSWER)
        }
        assertEquals<Request>(Request.Answer("search", MessageTarget(thread, "message-1")), issued.single())
        question = Question("search")
        val retry = assertNotNull(owner.replace(saved))
        assertNotNull(retry.longPress(2)).choose(Action.ANSWER)
        assertEquals<Request>(Request.Answer("search", MessageTarget(thread, "other")), issued.last())
        assertEquals(2, issued.size)
    }

    @Test
    fun onlyTheRetainedCursorCanReplaceTheScreenAndDepartureSettlesTheClock() {
        var now = 10L
        val owner = Selection("one", rows, 1_000, { null }, issued::add)
        val first = assertNotNull(owner.replace { now })
        first.tap(1)
        first.scrubber.play()
        now += 150
        val copy = assertNotNull(owner.save(first))
        assertEquals(Selection.Saved("one", 400, null), copy)
        now += 90_000
        val next = assertNotNull(owner.replace(copy) { now })
        assertEquals(400L, next.scrubber.positionMs)
        assertEquals("line-3", next.highlighted?.text)
        assertFalse(next.scrubber.playing)
        assertNull(owner.save(first))
        assertNull(owner.replace(copy.copy(occurrence = "two")))
        assertNull(owner.replace(copy.copy(positionMs = 401)))
        assertNull(owner.replace(copy.copy(selected = rows[3].target)))
        assertNotNull(next.longPress(3)).choose(Action.SAVE)
        assertEquals<Request>(Request.Save(MessageTarget(thread, "message-3")), issued.single())
        next.tap(5)
        val recent = assertNotNull(owner.save(next))
        assertNull(owner.replace(copy))
        val current = assertNotNull(owner.replace(recent))
        val menu = assertNotNull(current.longPress(5))
        owner.withdraw()
        menu.choose(Action.SAVE)
        assertNull(owner.replace(recent))
        assertNull(owner.replace())
        assertEquals(1, issued.size)
    }

    @Test
    fun equalTranscriptsCannotSubstituteAnotherOccurrenceOrItsMessageTargets() {
        val first = Selection("one", rows, 1_000, { null }, issued::add)
        val second = Selection("two", rows, 1_000, { null }, issued::add)
        val copy = assertNotNull(first.save(assertNotNull(first.replace())))
        first.withdraw()
        assertNull(second.replace(copy))
        val replaced = assertNotNull(second.replace())
        val menu = assertNotNull(replaced.longPress(0))
        assertNotNull(second.replace())
        menu.choose(Action.SAVE)
        replaced.tap(5)
        assertEquals(0L, replaced.scrubber.positionMs)
        assertTrue(issued.isEmpty())
        for (wrong in listOf(rows[0].target, MessageTarget(ThreadId("foreign"), "message-2"))) {
            val bad = listOf(rows[0], Entry(rows[1].row, wrong))
            assertFailsWith<IllegalArgumentException> { RecordingView(bad, 1_000, { null }, issued::add) }
        }
    }

    @Test
    fun replacementDuringAnAnswerLookupCannotSpendTheCurrentOpening() {
        question = Question("search")
        lateinit var owner: Selection
        var replace = false
        owner = Selection("one", rows, 1_000, {
            if (replace) owner.replace()
            question
        }, issued::add)
        val menu = assertNotNull(owner.replace()?.longPress(1))
        replace = true
        menu.choose(Action.ANSWER)
        assertTrue(issued.isEmpty())
        replace = false
        assertNotNull(owner.replace()?.longPress(1)).choose(Action.ANSWER)
        assertEquals<Request>(Request.Answer("search", MessageTarget(thread, "message-2")), issued.single())
    }

    @Test
    fun transportFailureCannotCommitACursorOrReopenDuringRetirement() {
        val owner = Selection("take", rows, 1_000, { null }, issued::add)
        val retained = assertNotNull(owner.save(assertNotNull(owner.replace())))
        assertNull(owner.replacePlayback(retained.copy(positionMs = 5)) { error("early claim") })
        val cursor = Scrubber(1_000, view.scrubber.ticksMs)
        val transport = object : Playback by cursor {
            override fun close() {
                cursor.close()
                assertNull(owner.replace())
                error("uncertain stop")
            }
        }
        val first = assertNotNull(owner.replacePlayback(retained) { transport })
        first.tap(1)
        assertFailsWith<IllegalStateException> { owner.save(first) }
        assertNull(owner.save(first))
        assertTrue(cursor.isClosed)
        assertEquals(0L, assertNotNull(owner.replace(retained)).scrubber.positionMs)
    }
}
