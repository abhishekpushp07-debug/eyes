package studio.apps.recorder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.recorder.play.RecordingView
import studio.apps.recorder.play.RecordingView.Action
import studio.apps.recorder.play.RecordingView.Entry
import studio.apps.recorder.play.RecordingView.MessageTarget
import studio.apps.recorder.play.RecordingView.Request
import studio.apps.recorder.play.RecordingView.Question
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
}
