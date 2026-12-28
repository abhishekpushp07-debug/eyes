package studio.apps.recorder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import studio.apps.recorder.play.RecordingView
import studio.apps.recorder.play.RecordingView.Entry
import studio.apps.recorder.play.RecordingView.MessageTarget
import studio.engine.query.RecordingRow
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingPlayback.Caption
import studio.apps.recorder.play.RecordingPlayback.Occurrence

class RecordingPlaybackTest {
    private val lines = listOf(Caption(200, "A"), Caption(5000, "B"), Caption(7000, "C"))
    private val events = mutableListOf<String>()
    private val clip = object : RecordingPlayback.VoiceClip {
        override var positionMs = 0L
        override fun play(fromMs: Long, untilMs: Long) {
            events += "play $fromMs..<$untilMs"
            positionMs = fromMs
        }
        override fun pause() { events += "pause" }
        override fun seek(toMs: Long) {
            events += "seek $toMs"
            positionMs = toMs
        }
        override fun release() { events += "release" }
        override fun fadeOut(durationMs: Long) { events += "fade $durationMs" }
    }
    private val finished = RecordingPlayback(lines, 8000, Occurrence(clip))
    private fun live(soundOn: Boolean = true) = RecordingPlayback(lines, 8000, Occurrence(clip), soundOn) {
        events += "reveal ${it.text}"
    }

    @Test fun playerClockAndExactMarkDriveCaption() {
        finished.play()
        finished.advanceBy(6000)
        assertNull(finished.highlighted)
        clip.positionMs = 4999
        finished.advanceBy(0)
        assertEquals(lines[0], finished.highlighted)
        clip.positionMs = 5200
        finished.advanceBy(0)
        assertEquals(5200L, finished.positionMs)
        assertEquals(lines[1], finished.highlighted)
        finished.seekLine(2)
        assertEquals(7000L, clip.positionMs)
        finished.seek(5000)
        assertEquals(lines[1], finished.highlighted)
        assertEquals(listOf("play 0..<8000", "seek 7000", "seek 5000"), events)
    }

    @Test fun pausedSeekStartsAtMarkAndResumeRequiresBothFocusAndScreen() {
        finished.seekLine(1)
        finished.play()
        clip.positionMs = 5345
        finished.focus(false)
        finished.visible(false)
        clip.positionMs = 0
        finished.focus(true)
        finished.play()
        assertFalse(finished.playing)
        finished.visible(true)
        assertFalse(finished.playing)
        finished.play()
        clip.positionMs = 5666
        finished.visible(false)
        finished.visible(true)
        finished.focus(false)
        finished.play()
        assertFalse(finished.playing)
        finished.focus(true)
        finished.play()
        assertEquals(listOf("seek 5000", "play 5000..<8000", "pause",
            "play 5345..<8000", "pause", "play 5666..<8000"), events)
    }

    @Test fun endPausesAndReplayRestarts() {
        finished.play()
        clip.positionMs = 8000
        finished.advanceBy(1)
        assertFalse(finished.playing)
        finished.play()
        assertEquals(0L, clip.positionMs)
        finished.seek(Long.MAX_VALUE)
        assertFalse(finished.playing)
        assertEquals(8000L, finished.positionMs)
    }

    @Test fun liveHurryCutsBeforeOneRevealAndStaleCompletionCannotRevealNext() {
        val recording = live()
        recording.beginLine(0)
        recording.hurry()
        recording.hurry()
        recording.beginLine(1)
        recording.finishLine(0)
        clip.positionMs = 7000
        recording.advanceBy(1)
        assertFalse(recording.playing)
        recording.finishLine(1)
        recording.beginLine(2)
        assertEquals(listOf("play 200..<5000", "fade 40", "reveal A",
            "play 5000..<7000", "reveal B", "play 7000..<8000"), events)
    }

    @Test fun liveResumeRetainsBoundAndHurryWhilePausedNeverRestarts() {
        val recording = live()
        recording.beginLine(0)
        clip.positionMs = 888
        recording.focus(false)
        recording.focus(true)
        recording.play()
        recording.visible(false)
        recording.hurry()
        recording.visible(true)
        recording.play()
        assertEquals(listOf("play 200..<5000", "pause", "play 888..<5000", "pause", "reveal A"), events)
    }

    @Test fun mutedClockAndDirectorNeverTouchAudio() {
        val silent = RecordingPlayback(lines, 8000, Occurrence(clip), false)
        silent.play()
        silent.advanceBy(5200)
        assertEquals(lines[1], silent.highlighted)
        silent.seekLine(2)
        silent.advanceBy(Long.MAX_VALUE)
        assertFalse(silent.playing)
        val recording = live(false)
        recording.beginLine(0)
        recording.hurry()
        assertEquals(listOf("reveal A"), events)
    }

    @Test fun malformedOrUnwrittenSoundCannotStart() {
        for (captions in listOf(emptyList(), lines.reversed(), lines + lines.last(),
            lines + Caption(8000, "D"), lines + Caption(7200, " "))) {
            assertFailsWith<IllegalArgumentException> { RecordingPlayback(captions, 8000, Occurrence(clip)) }
        }
        assertFailsWith<IllegalArgumentException> { live().beginLine(1) }
        assertEquals(emptyList(), events)
    }

    @Test fun finishedViewAndClipShareOneCursorAcrossArrivalAndSeek() {
        val rows = lines.mapIndexed { index, line ->
            Entry(RecordingRow(line.markMs, ContactId("a"), line.text, false),
                MessageTarget(ThreadId("t"), "row-$index"))
        }.toMutableList()
        rows.add(1, Entry(RecordingRow.notification(1000), null))
        val view = RecordingView(rows, 8000, { null }, { error("unexpected action") }, finished)
        assertNull(view.audioNote)
        view.scrubber.play()
        clip.positionMs = 5200
        view.scrubber.advanceBy(1)
        assertEquals(rows[2], view.highlighted)
        view.tap(1)
        view.tap(3)
        assertEquals(7000L, clip.positionMs)
        view.close()
        view.close()
        view.scrubber.seek(0)
        assertEquals(listOf("play 0..<8000", "seek 7000", "pause", "release"), events)
    }

    @Test fun oldCopiesCannotReclaimOrReleaseAfterDisposal() {
        val authority = Occurrence(clip)
        val snapshots = List(2) { lines.toList() }
        val owner = RecordingPlayback(lines, 8000, authority) { error("stale reveal") }
        owner.beginLine(0)
        val queued = owner.hurryAction()
        owner.close()
        queued()
        for (copy in snapshots) {
            assertFailsWith<IllegalStateException> { RecordingPlayback(copy, 8000, authority) }
            owner.close()
            owner.finishLine(0)
            owner.play()
        }
        assertEquals(listOf("play 200..<5000", "pause", "release"), events)
    }

    @Test fun muteDoesNotClaimTheVoiceOrPauseOnAudioFocusLoss() {
        val authority = Occurrence(clip)
        val silent = RecordingPlayback(lines, 8000, authority, false)
        silent.play()
        silent.focus(false)
        silent.advanceBy(5200)
        assertEquals(lines[1], silent.highlighted)
        silent.close()
        assertEquals(emptyList(), events)
        RecordingPlayback(lines, 8000, authority).close()
        assertEquals(listOf("release"), events)
    }

    @Test fun mutedPlaybackAcceptsTheSameCoincidentAndEmptyTicksAsTheSilentCursor() {
        val authority = Occurrence(clip)
        val coincident = listOf(Caption(50, "X"), Caption(50, "Y"))
        val muted = RecordingPlayback(coincident, 50, authority, soundOn = false)
        muted.play()
        muted.advanceBy(50)
        assertEquals(coincident.last(), muted.highlighted)
        assertFalse(muted.playing)
        muted.close()
        val empty = RecordingPlayback(emptyList(), 0, authority, soundOn = false)
        empty.play()
        assertFalse(empty.playing)
        empty.close()
        assertEquals(emptyList(), events)
        assertFailsWith<IllegalArgumentException> { RecordingPlayback(coincident, 50, authority) }
        RecordingPlayback(lines, 8000, authority).close()
        assertEquals(listOf("release"), events)
    }
}
