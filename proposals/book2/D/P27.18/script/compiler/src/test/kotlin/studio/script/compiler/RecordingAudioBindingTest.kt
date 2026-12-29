package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import studio.script.compiler.bind.RecordingAudioBinding as Binding
import studio.script.compiler.bind.RecordingAudioBinding.Bound
import studio.script.compiler.bind.RecordingAudioBinding.Rejected
import studio.script.compiler.bind.RecordingAudioBinding.Group
import studio.script.compiler.bind.RecordingAudioBinding.Path
import studio.script.compiler.bind.RecordingAudioBinding.Recording
import studio.script.compiler.bind.RecordingAudioBinding.Result
import studio.script.compiler.bind.RecordingAudioBinding.SpokenLine
import studio.script.compiler.bind.RecordingAudioBinding.Timing
import studio.script.compiler.bind.RecordingAudioBinding.VoiceAsset
import studio.script.compiler.bind.RecordingAudioBinding.VoiceLimits

class RecordingAudioBindingTest {
    private val lines = List(4) { SpokenLine("line-$it", 100L * it) }
    private val marks = listOf(0L, 200L, 800L, 1999L)
    private val voice = VoiceAsset("test", 2000, 4000)
    private val limits = VoiceLimits(maxDurationMs = 2000, maxBytes = 4000)
    private val single = listOf(Path("a", lines))
    private val branches = single + Path("b", lines.take(2))

    private fun bind(
        timing: Timing? = Timing.Shared(marks),
        paths: List<Path> = single,
        asset: VoiceAsset = voice,
        thread: String = "test-thread",
    ) = Binding.bind(thread, Recording("test-thread", paths), asset, timing, limits)

    private fun errorCode(result: Result) = assertIs<Rejected>(result).code

    @Test fun fourMarksReplaceOnlyComputedOffsetsAndAreSnapshotted() {
        val mutable = marks.toMutableList()
        val bound = assertIs<Bound>(bind(Timing.Shared(mutable)))
        mutable.clear()
        val path = bound.paths.getValue("a")
        assertEquals(marks, path.map { it.offsetMs })
        assertEquals(lines.map { it.text }, path.map { it.text })
        assertEquals(300L, lines.last().offsetMs)
        assertEquals("test-thread", bound.thread)
        assertEquals(voice, bound.voice)
    }

    @Test fun countAndMissingMarksHaveDifferentDiagnostics() {
        assertEquals("BIND_RECORDING_MARKS_COUNT", errorCode(bind(Timing.Shared(marks.take(3)))))
        assertEquals("BIND_RECORDING_AUDIO_UNMARKED", errorCode(bind(null)))
        assertEquals("BIND_RECORDING_AUDIO_UNMARKED", errorCode(bind(Timing.Shared(emptyList()))))
        assertEquals("BIND_RECORDING_AUDIO_UNMARKED", errorCode(bind(Timing.ByBranch(emptyList()))))
    }

    @Test fun everyPathMustBeCoveredExactly() {
        assertIs<Bound>(bind(paths = single + Path("b", lines)))
        assertEquals("BIND_RECORDING_MARKS_COUNT", errorCode(bind(paths = branches)))
        val groups = listOf(Group("b", listOf(300L, 1300L)), Group("a", marks))
        val bound = assertIs<Bound>(bind(Timing.ByBranch(groups), branches))
        val offsets = bound.paths.mapValues { (_, path) -> path.map { it.offsetMs } }
        assertEquals(groups.associate { it.branch to it.marks }, offsets)
        for (bad in listOf(
            groups.drop(1), groups + Group("extra", marks), groups + groups.first(),
            groups.drop(1) + Group("b", marks), groups.drop(1) + Group("c", marks),
        )) {
            assertEquals("BIND_RECORDING_MARKS_COUNT", errorCode(bind(Timing.ByBranch(bad), branches)))
        }
    }

    @Test fun invalidTimingOnAnyPathRejectsTheWholeBinding() {
        for (bad in listOf(listOf(-1L, 0L), listOf(2L, 2L), listOf(3L, 2L), listOf(0L, 2000L))) {
            val groups = Timing.ByBranch(listOf(Group("a", marks), Group("b", bad)))
            assertEquals("BIND_RECORDING_MARKS_RANGE", errorCode(bind(groups, branches)))
        }
    }

    @Test fun rejectOverBudgetMissingAssetAndUncaptionedSound() {
        for (bad in listOf(voice.copy(durationMs = 2001), voice.copy(bytes = 4001),
            voice.copy(bytes = 0), voice.copy(id = ""))) {
            assertEquals("BIND_RECORDING_VOICE_LIMIT", errorCode(bind(asset = bad)))
        }
        assertIs<Rejected>(bind(paths = emptyList()))
        assertIs<Rejected>(bind(paths = listOf(Path("a", lines.drop(1) + SpokenLine(" ", 400)))))
    }

    @Test fun wrongThreadAndDuplicateResolvedPathsCannotAcquireAudio() {
        assertEquals("BIND_RECORDING_PATH", errorCode(bind(thread = "other")))
        assertEquals("BIND_RECORDING_PATH", errorCode(bind(paths = single + single)))
        assertEquals("BIND_RECORDING_PATH", errorCode(bind(paths = listOf(Path(" ", lines)))))
    }

    @Test fun oneBadAlternativeRejectsAllEvenWhenEveryPathHasTheSameLineCount() {
        val paths = single + Path("b", lines.reversed())
        val bad = listOf(Group("a", marks), Group("b", marks.dropLast(1) + voice.durationMs))
        val failure = assertIs<Rejected>(bind(Timing.ByBranch(bad), paths))
        assertEquals("b", failure.branch)
        assertEquals("BIND_RECORDING_MARKS_RANGE", failure.code)
    }

    @Test fun branchOutputPreservesEveryOccurrenceAndSurvivesInputReuse() {
        val repeated = List(4) { SpokenLine("same", 0) }.toMutableList()
        val offset = marks.toMutableList()
        val paths = listOf(Path("a", repeated))
        val timing = Timing.ByBranch(listOf(Group("a", offset)))
        val bound = assertIs<Bound>(bind(timing, paths))
        repeated.clear()
        offset.clear()
        assertEquals(marks.map { SpokenLine("same", it) }, bound.paths.getValue("a"))
    }
}
