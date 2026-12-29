package studio.script.compiler

import kotlin.test.*
import studio.apps.recorder.play.RecordingPlayback
import studio.kernel.ThreadId
import studio.script.compiler.bind.RecordingAudioBinding as Binding
import studio.script.compiler.resolve.RecordingResolver as R
import studio.script.model.SpeechProfile

/** Test-only bridge from positions on one path to the binding and playback inputs. */
class ResolvedPlaybackTest {
    @Test fun onlyRecordedSpeechCanReachThePlayerAndCollapsedTicksCannotAuthorizeVoice() {
        val profile = SpeechProfile()
        val steps = listOf(R.On, R.Context(ThreadId("r"), "Room"), R.Line("A", profile),
            R.Notice(ThreadId("n")), R.Line("B", profile), R.Gap(1_000_000), R.Off(1),
            R.Line("after", profile), R.Scene, R.Line("next", profile))
        val take = assertIs<R.Plans>(R.resolve(steps)).takes.single()
        val speech = take.marks.mapNotNull { mark ->
            val line = steps[mark.position] as? R.Line ?: return@mapNotNull null
            Binding.SpokenLine(line.text, mark.offsetMs)
        }
        fun track(lines: List<Binding.SpokenLine>) = RecordingPlayback.Track(
            lines.map { RecordingPlayback.Caption(it.offsetMs, it.text) }, take.durationMs)
        val silent = track(speech)
        assertFalse(silent.hasVoiceMarks)
        val cursor = RecordingPlayback(silent)
        assertEquals(listOf(0L, 0L), cursor.ticksMs)
        assertEquals("B", cursor.highlighted?.text)
        cursor.close()

        val id = take.definition.thread.value
        fun bind(vararg ticks: Long) = Binding.bind(id,
            Binding.Recording(id, listOf(Binding.Path("selected", speech))),
            Binding.VoiceAsset("clip", take.durationMs, 64), Binding.Timing.Shared(ticks.toList()),
            Binding.VoiceLimits(1000, 128))
        assertEquals("BIND_RECORDING_MARKS_RANGE", assertIs<Binding.Rejected>(bind(0, 0)).code)
        assertEquals("BIND_RECORDING_MARKS_COUNT", assertIs<Binding.Rejected>(bind(0, 50, 90)).code)
        val marked = track(assertIs<Binding.Bound>(bind(100, 650)).paths.getValue("selected"))
        assertTrue(marked.hasVoiceMarks)
        assertEquals(listOf(RecordingPlayback.Caption(100, "A"), RecordingPlayback.Caption(650, "B")), marked.lines)
    }
}
