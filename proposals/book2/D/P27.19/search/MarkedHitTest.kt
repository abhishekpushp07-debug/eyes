package studio.apps.recorder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingView
import studio.apps.recorder.play.RecordingView.Action
import studio.apps.recorder.play.RecordingView.Request
import studio.engine.markedHit

class MarkedHitTest {
    private val hit = markedHit()
    private val track = RecordingPlayback.Track.finished(hit.rows.map { row ->
        RecordingView.Entry(row.caption, row.messageId?.let { RecordingView.MessageTarget(hit.thread, it) })
    }, hit.writtenLengthMs)
    private val audio = RecordingPlayback.Selection().apply { focus(true) }
    private val question = RecordingView.Question("q")
    private val sent = mutableListOf<Request>()
    private val screens = audio.Finished("take", track, { question }, sent::add)
    private var now = 10L

    private class Clip : RecordingPlayback.VoiceClip {
        override var positionMs = 0L
        var fail = false
        var audible = false
        var releases = 0
        var confirm = true
        override fun seek(toMs: Long) {
            check(!fail)
            positionMs = toMs
        }
        override fun play(fromMs: Long, untilMs: Long) {
            check(fromMs == positionMs && untilMs == 8000L && releases == 0)
            audible = true
        }
        override fun pause() { audible = false }
        override fun fadeOut(durationMs: Long) = error("finished")
        override fun confirmSilence() = confirm && !audible
        override fun release() {
            check(!audible)
            releases++
        }
    }

    @Test fun failedSearchSeekClosesThePlayingClipAndDiscardsItsPendingMenu() {
        val clip = Clip()
        val first = assertNotNull(screens.replace(audio.select(track, clip)))
        val stale = assertNotNull(first.longPress(0))
        first.scrubber.play()
        clip.fail = true
        assertFailsWith<IllegalStateException> { first.tap(hit.selectedRow) }
        assertTrue(first.scrubber.isClosed)
        assertFalse(clip.audible)
        stale.choose(Action.ANSWER)
        assertTrue(sent.isEmpty())
        assertNull(screens.save(first))
        audio.withdraw()
        assertEquals(1, clip.releases)
        val next = assertNotNull(screens.replace(audio.select(track, Clip())))
        assertEquals(0L, next.scrubber.positionMs)
        assertNull(next.selected)
        screens.withdraw()
        audio.withdraw()
    }

    @Test fun oneCursorCarriesTheExactHitThroughMuteAndBackToVoice() {
        val clip = Clip()
        val first = assertNotNull(screens.replace(audio.select(track, clip)))
        first.tap(hit.selectedRow)
        assertEquals(5000L, clip.positionMs)
        assertNull(first.longPress(1))
        val stale = assertNotNull(first.longPress(hit.selectedRow))
        val saved = assertNotNull(screens.save(first))
        audio.withdraw()
        assertEquals(1, clip.releases)
        val muted = assertNotNull(screens.replaceMuted(saved) { now })
        assertEquals("no audio kept", muted.audioNote)
        assertEquals("selected", muted.selected?.target?.messageId)
        assertEquals(muted.selected, muted.highlighted)
        assertFalse(muted.scrubber.playing)
        stale.choose(Action.ANSWER)
        assertTrue(sent.isEmpty())
        assertNotNull(muted.longPress(hit.selectedRow)).choose(Action.ANSWER)
        assertEquals<Request>(Request.Answer("q", RecordingView.MessageTarget(hit.thread, "selected")), sent.single())
        muted.scrubber.play()
        now += 200
        val recent = assertNotNull(screens.save(muted))
        assertNull(recent.selected)
        assertEquals(5200L, recent.positionMs)
        assertNull(screens.replaceMuted(saved) { now })
        val next = Clip()
        val grant = audio.select(track, next)
        assertNull(screens.replaceMuted(recent) { now })
        assertNull(screens.replace(grant, saved))
        val restored = assertNotNull(screens.replace(grant, recent))
        assertFalse(restored.scrubber.playing)
        assertEquals(5200L, next.positionMs)
        assertEquals("selected", restored.highlighted?.target?.messageId)
        assertNull(restored.selected)
        assertEquals(listOf(Action.SAVE), assertNotNull(restored.longPress(hit.selectedRow)).actions)
        restored.scrubber.play()
        assertTrue(next.audible)
        screens.withdraw()
        audio.withdraw()
        assertEquals(1, next.releases)
    }

    @Test fun mutedFallbackCannotBypassAnUnconfirmedStop() {
        val clip = Clip().apply { confirm = false }
        val first = assertNotNull(screens.replace(audio.select(track, clip)))
        first.scrubber.play()
        assertFailsWith<IllegalStateException> { screens.save(first) }
        audio.withdraw()
        assertNull(screens.replaceMuted { now })
        assertEquals(0, clip.releases)
    }
}
