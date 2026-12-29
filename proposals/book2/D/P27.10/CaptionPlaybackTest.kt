package review.d1

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingView
import studio.engine.director.Pace
import studio.engine.director.PacingMath
import studio.engine.director.SpeechReveal
import studio.engine.query.RecordingRow
import studio.engine.session.RecorderSelector
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.SpeechProfile
import studio.ui.phone.speech.CaptionLayout
import studio.ui.phone.speech.SpeakingState
import studio.ui.phone.speech.captionScrollTarget

/** Cross-module harness only. Production phone code depends on neither recorder nor director internals. */
class CaptionPlaybackTest {
    private val room = ThreadId("room")
    private val person = ContactId("peer")
    private fun layout(rows: List<RecordingRow>, active: SpeakingState? = null) =
        CaptionLayout(rows, active, { it?.value ?: "Me" }, "Notice")

    @Test fun tapStartsTheCurrentLineAndHurryReplacesItWithoutAnotherScroll() {
        val selector = RecorderSelector()
        val take = checkNotNull(selector.start(room, "Room"))
        val mine = SpeechReveal.Line(ContactId("local"), "one two three four", SpeechProfile(), 400, mine = true)
        var now = 0L
        var active: SpeakingState? = null
        fun view() = layout(selector.recordingRows(room), active)
        val queue = SpeechReveal(room, PacingMath(), Pace.NORMAL) { at, event ->
            when (event) {
                is SpeechReveal.Speaking -> {
                    assertEquals(mine.contact, event.contact)
                    assertTrue(selector.speaking(take, event.contact))
                    active = SpeakingState(event.contact, mine.text, mine.mine, event.durationMs) { now - at }
                }
                is SpeechReveal.Revealed -> {
                    assertTrue(selector.reveal(take, 2, event.row))
                    active = null
                }
                is SpeechReveal.ForeignNotice -> assertTrue(selector.notice(take, 1, event.context, event.offsetMs))
            }
        }
        queue.enqueue(SpeechReveal.ForeignNotice(ThreadId("other"), 400))
        queue.enqueue(mine)
        now = 6000
        queue.advanceTo(now)
        assertEquals("Notice", view().lines.single().text)
        queue.tap()
        val live = view()
        assertEquals(1, captionScrollTarget(1, live.lines.size, false))
        now += 800
        queue.advanceTo(now)
        val end = live.drawLast(false) { _, _, _ -> }
        assertEquals("one two", live.lines.last().text.take(end))
        assertTrue(selector.recordingRows(room).single().isNotification)
        queue.hurry()
        val done = view()
        assertNull(captionScrollTarget(live.lines.size, done.lines.size, false))
        assertEquals(listOf("Notice", mine.text), done.lines.map { it.text })
        assertTrue(done.lines.last().alignEnd)
        assertEquals(mine.text.length, done.drawLast(false) { _, _, _ -> error("meter after hurry") })
    }

    @Test fun silentReplayKeepsFinishedBodiesWholeAcrossAMarkerAndASeek() {
        val rows = listOf(
            RecordingRow(0, person, "blue green", false),
            RecordingRow.notification(400),
            RecordingRow(400, null, "red yellow", true),
        )
        val entries = rows.mapIndexed { i, row ->
            RecordingView.Entry(row, if (row.isNotification) null else RecordingView.MessageTarget(room, "m$i"))
        }
        var clock = 0L
        val player = RecordingPlayback(RecordingPlayback.Track.finished(entries, 800), clockMs = { clock })
        val view = RecordingView(entries, 800, { null }, { error("action") }, player)
        val captions = layout(view.rows.map { it.row })
        assertEquals(listOf("peer", null, "Me"), captions.lines.map { it.name })
        assertTrue(!player.hasSound)
        player.play()
        clock = 400
        player.frame()
        assertSame(entries[2], view.highlighted)
        view.tap(1)
        assertSame(entries[2], view.highlighted)
        view.tap(0)
        assertSame(entries.first(), view.highlighted)
        assertEquals(rows.last().text.length, captions.drawLast(false) { _, _, _ -> error("meter") })
        view.close()
    }
}
