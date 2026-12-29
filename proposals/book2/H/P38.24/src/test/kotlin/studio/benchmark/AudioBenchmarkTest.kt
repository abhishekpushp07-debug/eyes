package studio.benchmark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.benchmark.AudioBenchmark.Day
import studio.benchmark.AudioBenchmark.Line
import studio.benchmark.AudioBenchmark.Pause
import studio.benchmark.AudioBenchmark.Timing

class AudioBenchmarkTest {
    private val ms = 1_000_000L
    private val sleep = 10_000 * ms
    private val lines = listOf(
        Line(0, false, 0, 99 * ms, 277 * ms),
        Line(1, true, 200 * ms, 280 * ms),
        Line(2, true, 600 * ms, 680 * ms + 1)
    )
    private val day = Day(lines, 12, 15, 8192)
    private val resumed = lines.last().copy(revealNs = sleep + 600 * ms, firstAudibleNs = sleep + 680 * ms)
    private val replay = Day(lines.take(2) + resumed, 9, 9, 4096)
    private val pause = Pause(500 * ms, 500 * ms + sleep, 0, 75, 75, 75)

    @Test fun latencyStartsAtRevealAndOnlyWarmOnsetsHaveABudget() {
        val report = AudioBenchmark.reduce(day, replay, pause)
        assertEquals(listOf(Timing(99 * ms, false, 3 * ms), Timing(80 * ms, true, null),
            Timing(80 * ms + 1, true, null)), report.ordinary.timings)
        assertEquals(listOf(false, false, true), report.ordinary.timings.map { it.warmLate })
        assertFalse(report.interrupted.timings.any { it.warmLate })
    }

    @Test fun gapRunsFromFirstSilentBoundaryToNextOnsetAndRetainsOverlap() {
        for (gap in listOf(0L, -1L, 1L)) {
            val cut = lines.first().copy(cutEndNs = lines[1].firstAudibleNs - gap)
            val run = day.copy(lines = listOf(cut) + lines.drop(1))
            assertEquals(gap, AudioBenchmark.reduce(run, replay, pause).ordinary.timings.first().cutGapNs)
        }
    }

    @Test fun exclusiveCutEndMustLeaveAnAudibleSpan() {
        val first = lines.first()
        fun run(end: Long) = day.copy(lines = listOf(first.copy(cutEndNs = end)) + lines.drop(1))
        assertThrows(IllegalArgumentException::class.java) {
            AudioBenchmark.reduce(run(first.firstAudibleNs), replay, pause)
        }
        val report = AudioBenchmark.reduce(run(first.firstAudibleNs + 1), replay, pause)
        assertEquals(lines[1].firstAudibleNs - first.firstAudibleNs - 1, report.ordinary.timings.first().cutGapNs)
    }

    @Test fun eachRunHasItsOwnUnderrunDeltaAndResidentCueCountInBytes() {
        val report = AudioBenchmark.reduce(day, replay, pause)
        assertEquals(3L, report.ordinary.underruns)
        assertEquals(8192L, report.ordinary.loadedCueBytes)
        assertEquals(0L, report.interrupted.underruns)
        assertEquals(4096L, report.interrupted.loadedCueBytes)
    }

    @Test fun silenceAndResumeAreSeparateAndEqualDriftStillFails() {
        fun trace(p: Pause) = AudioBenchmark.reduce(day, replay, p)
        assertEquals(sleep, trace(pause).screenOffNs)
        assertTrue(trace(pause).quietBeforeResume)
        assertTrue(trace(pause).inStep)
        assertFalse(trace(pause.copy(playingBeforeResume = 1)).quietBeforeResume)
        assertFalse(trace(pause.copy(resumedVoiceTick = 74)).inStep)
        assertFalse(trace(pause.copy(resumedCaptionTick = 76)).inStep)
        assertFalse(trace(pause.copy(frozenTick = 74)).inStep)
    }

    @Test fun rejectMissingOrDisorderedSamplesAndBrokenCounters() {
        val last = lines.last()
        val malformed = listOf(last.copy(ordinal = 1), last.copy(cutEndNs = 900 * ms),
            last.copy(revealNs = 1), last.copy(firstAudibleNs = last.revealNs - 1))
        val runs = malformed.map { day.copy(lines = lines.take(2) + it) } + listOf(
            day.copy(lines = lines.dropLast(1)), day.copy(lines = lines.map { it.copy(warm = false) }),
            day.copy(lines = lines.map { it.copy(cutEndNs = null) }),
            day.copy(lines = listOf(lines.first().copy(cutEndNs = 0)) + lines.drop(1)),
            day.copy(underrunsBefore = 16), day.copy(underrunsBefore = -1), day.copy(loadedCueBytes = -1)
        )
        for (run in runs) assertThrows(IllegalArgumentException::class.java) {
            AudioBenchmark.reduce(run, replay, pause)
        }
    }

    @Test fun rejectShortOrMisplacedPausesAndOnsetsStraddlingSleep() {
        for (p in listOf(pause.copy(onNs = pause.onNs - 1), pause.copy(offNs = 0),
            pause.copy(onNs = resumed.revealNs + 1), pause.copy(playingBeforeResume = -1),
            pause.copy(frozenTick = -1), pause.copy(offNs = 250 * ms))) {
            assertThrows(IllegalArgumentException::class.java) { AudioBenchmark.reduce(day, replay, p) }
        }
    }

    @Test fun rejectCutGapsAndOverlapsSpanningSleep() {
        for ((index, end) in listOf(1 to 450 * ms, 1 to pause.offNs, 1 to pause.onNs - 1, 0 to pause.onNs)) {
            val cut = replay.lines.mapIndexed { i, line -> if (i == index) line.copy(cutEndNs = end) else line }
            assertThrows(IllegalArgumentException::class.java) {
                AudioBenchmark.reduce(day, replay.copy(lines = cut), pause)
            }
        }
    }
}
