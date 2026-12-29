package studio.script.compiler

import kotlin.test.*
import studio.apps.recorder.play.RecordingPlayback as Player
import studio.apps.recorder.play.RecordingView
import studio.engine.query.RecordingRow
import studio.kernel.ThreadId
import studio.script.compiler.bind.RecordingAudioBinding as Binding
import studio.script.compiler.resolve.RecordingResolver as R
import studio.script.model.SpeechProfile

class DivergentPlaybackTest {
    private val profile = SpeechProfile()
    private val context = R.Context(ThreadId("room"), "Room")
    private val notice = R.Notice(ThreadId("elsewhere"))
    private val start = listOf(R.On, context, R.Line("A", profile), notice, R.Line("B", profile))
    private val tail = listOf(R.Off(8), R.Line("after"), notice, R.Scene, R.Line("next"))
    private val short = listOf(R.Line("outside")) + start + tail
    private val full = start + R.Line("C", profile) + tail
    private val groups = Binding.Timing.ByBranch(listOf(
        Binding.Group("full", listOf(200, 5000, 7000)),
        Binding.Group("short", listOf(200, 3500)),
    ))
    private fun bind(
        first: List<R.Step> = short,
        second: List<R.Step> = full,
        timing: Binding.Timing = groups,
    ) = bindPaths("room", listOf("short" to first, "full" to second),
        Binding.VoiceAsset("voice", 8000, 64), timing, Binding.VoiceLimits(9000, 128))

    @Test fun invalidSiblingBeforeStartOrStopBlocksTheEntireBinding() {
        fun rejected(code: String, steps: List<R.Step>) {
            assertEquals<Binding.Result>(Binding.Rejected(code, "full"), bind(second = steps))
        }
        rejected("SEMANTIC_RECORDING_NO_START", full.drop(1))
        rejected("SEMANTIC_RECORDING_NEVER_STOPPED", start + R.Line("C", profile))
        rejected("SEMANTIC_RECORDING_OVERLAP", start + R.On + tail)
        rejected("BIND_RECORDING_PATH", full + full)
        rejected("BIND_RECORDING_PATH", listOf(R.Scene, R.Line("outside")))
        assertEquals<Binding.Result>(Binding.Rejected("BIND_RECORDING_MARKS_COUNT", "full"),
            bind(timing = Binding.Timing.Shared(listOf(200, 3500))))
    }

    private class Clip(override val voicePath: Player.VoicePath?) : Player.VoiceClip {
        override var positionMs = 0L
        var audible = false
        var confirmed = true
        var releases = 0
        override fun play(fromMs: Long, untilMs: Long) {
            check(fromMs == positionMs && untilMs == 8000L && releases == 0)
            audible = true
        }
        override fun seek(toMs: Long) { positionMs = toMs }
        override fun pause() { audible = false }
        override fun fadeOut(durationMs: Long) = error("finished take")
        override fun confirmSilence() = confirmed && !audible
        override fun release() {
            check(!audible)
            releases++
        }
    }

    @Test fun divergentMarksReachOnlyTheirOwnClipEvenAfterSourceMutation() {
        val mutable = full.toMutableList()
        val result = assertIs<Binding.Bound>(bind(second = mutable))
        val first = assertNotNull(result.trackFor("short"))
        val second = assertNotNull(result.trackFor("full"))
        assertNull(result.trackFor("missing"))
        assertEquals(listOf("A", "B"), first.lines.map { it.text })
        assertEquals(listOf("A", "B", "C"), second.lines.map { it.text })
        val audio = Player.Selection().apply { focus(true) }
        val longClip = Clip(second.voicePath)
        val shortClip = Clip(first.voicePath)
        val playing = Player(second, audio.select(second, longClip))
        playing.seekLine(1)
        playing.play()
        mutable.clear()
        assertEquals(5000L, longClip.positionMs)
        assertFailsWith<IllegalArgumentException> { audio.select(second, shortClip) }
        assertTrue(longClip.audible)
        assertEquals(0, shortClip.releases)
        longClip.positionMs = 5200
        playing.frame()
        assertEquals(Player.Caption(5000, "B"), playing.highlighted)
        val replacement = Player(first, audio.select(first, shortClip))
        assertTrue(playing.isClosed)
        assertEquals(1, longClip.releases)
        replacement.seekLine(1)
        replacement.play()
        assertEquals(3500L, shortClip.positionMs)
        assertEquals(Player.Caption(3500, "B"), replacement.highlighted)
        audio.withdraw()
        assertEquals(1, shortClip.releases)
    }

    @Test fun constructingAnOccurrenceCannotBypassSelectionOrSpendTheCurrentGrant() {
        val result = assertIs<Binding.Bound>(bind())
        val track = assertNotNull(result.trackFor("full"))
        val sibling = assertNotNull(result.trackFor("short"))
        val audio = Player.Selection().apply { focus(true) }
        val current = Clip(track.voicePath)
        val valid = audio.select(track, current)
        val other = Clip(sibling.voicePath)
        val forged = audio.Occurrence(track, other)
        assertFailsWith<IllegalStateException> { Player(track, forged) }
        assertFailsWith<IllegalStateException> { Player(sibling, valid) }
        val playing = Player(track, valid)
        playing.play()
        assertTrue(current.audible)
        assertFalse(other.audible)
        audio.withdraw()
        assertEquals(1, current.releases)
        assertEquals(0, other.releases)
    }

    @Test fun equalCaptionsCannotCrossBranchesOrEscapeAnUnconfirmedStop() {
        val result = assertIs<Binding.Bound>(
            bind(second = start + tail, timing = Binding.Timing.Shared(listOf(200, 3500))))
        val first = assertNotNull(result.trackFor("short"))
        val second = assertNotNull(result.trackFor("full"))
        assertEquals(first.lines, second.lines)
        val rows = first.lines.mapIndexed { index, line ->
            RecordingView.Entry(RecordingRow(line.markMs, null, line.text, true),
                RecordingView.MessageTarget(context.thread, "row$index"))
        }.toMutableList()
        val track = Player.Track.finished(rows, first.durationMs, first.voicePath)
        val audio = Player.Selection().apply { focus(true) }
        val owner = audio.Finished("take", track, { null }) { error("no request") }
        val sibling = Clip(second.voicePath)
        assertFailsWith<IllegalArgumentException> { audio.select(track, sibling) }
        val current = Clip(first.voicePath)
        val view = assertNotNull(owner.replace(audio.select(track, current)))
        rows.clear()
        view.tap(1)
        view.scrubber.play()
        assertEquals(3500L, current.positionMs)
        current.confirmed = false
        assertFailsWith<IllegalStateException> { owner.save(view) }
        audio.withdraw()
        assertTrue(view.scrubber.isClosed)
        assertNull(owner.replaceMuted { 0L })
        assertFailsWith<IllegalStateException> { audio.select(second, sibling) }
        assertEquals(0, current.releases)
        assertEquals(0, sibling.releases)
    }
}
