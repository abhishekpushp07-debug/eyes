package studio.benchmark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.benchmark.ObjectsBenchmark.Action
import studio.benchmark.ObjectsBenchmark.Frame
import studio.benchmark.ObjectsBenchmark.Heat
import studio.benchmark.ObjectsBenchmark.Memory
import studio.benchmark.ObjectsBenchmark.Switch

class ObjectsBenchmarkTest {
    private val second = 1_000_000_000L
    private val minute = 60 * second
    private val switches = List(10) { i ->
        val request = (i + 1) * second
        Switch(request - second, request, request + 120_000_000)
    }
    private val heat = List(10) { Heat((it + 1) * minute, 0) }

    private fun runTrace(
        changes: List<Switch> = switches,
        light: Long = 5 * second,
        linked: Long = 10 * second,
        orbit: Long = 10 * minute,
        frames: Sequence<Frame> = (1..10).asSequence().map { Frame(it * minute, it * 1_000_000L) },
        samples: List<Heat> = heat,
        baseline: Long = 2_000_000,
        memory: Memory = Memory(3_000_000, 111_999_999, 1_999_999)
    ) = ObjectsBenchmark.reduce(changes, light, linked, orbit, frames, samples, baseline, memory)

    @Test fun switchClockStartsAtRequestAndCountsOneNanosecondOver() {
        val exact = runTrace()
        assertEquals(List(10) { 120_000_000L }, exact.switchNs)
        assertEquals(0, exact.lateSwitches)
        val last = switches.last()
        val slow = runTrace(switches.take(9) + last.copy(firstOtherFrameNs = last.firstOtherFrameNs + 1))
        assertEquals(120_000_001L, slow.switchNs.last())
        assertEquals(1, slow.lateSwitches)
    }

    @Test fun onlyTenSequentialPreloadedChangesQualify() {
        val first = switches.first()
        val bad = listOf(
            switches.take(9), switches + switches.last(), switches.reversed(),
            listOf(first.copy(readyNs = first.requestNs + 1)) + switches.drop(1),
            listOf(first.copy(firstOtherFrameNs = first.requestNs)) + switches.drop(1),
            listOf(first.copy(firstOtherFrameNs = switches[1].requestNs + 1)) + switches.drop(1)
        )
        for (changes in bad) assertThrows(IllegalArgumentException::class.java) { runTrace(changes) }
    }

    @Test fun eachOrbitMinuteIncludesItsFinalFrame() {
        val rows = runTrace().minutes
        assertEquals((1..10).toList(), rows.map { it.number })
        for (row in rows) {
            assertEquals(1, row.frames)
            assertEquals(row.number * 1_000_000L, row.p95Ns)
            assertEquals(listOf(heat[row.number - 1]), row.heat)
        }
    }

    @Test fun nearestRanksStayInTheirMinuteAndGapsStayVisible() {
        val frames = (20 downTo 1).map { Frame((21 - it) * second, it * 1_000_000L) } + Frame(minute + 1, 1)
        val rows = runTrace(frames = frames.asSequence()).minutes
        assertEquals(20, rows[0].frames)
        assertEquals(10_000_000L, rows[0].p50Ns)
        assertEquals(19_000_000L, rows[0].p95Ns)
        assertEquals(20_000_000L, rows[0].worstNs)
        assertEquals(1L, rows[1].p95Ns)
        assertEquals(0, rows[2].frames)
        assertNull(rows[2].p50Ns)
        assertNull(rows[2].p95Ns)
        assertNull(rows[2].worstNs)
    }

    @Test fun rawStatusAndActualGuardActionMayDifferOrBeDelayed() {
        val early = listOf(Heat(0, 0), Heat(minute, 1))
        val late = listOf(Heat(minute + 1, 0, Action.LIMIT), Heat(2 * minute, null, Action.STILLS))
        val rows = runTrace(samples = early + late + heat.drop(2)).minutes
        assertEquals(early, rows[0].heat)
        assertEquals(late, rows[1].heat)
    }

    @Test fun allSnapshotsUseTheSameBaselineEvenWhenClosingRefundsExtra() {
        assertEquals(Memory(1_000_000, 109_999_999, -1), runTrace().added)
        val exact = runTrace(memory = Memory(2_000_000, 112_000_000, 2_000_001))
        assertEquals(Memory(0, 110_000_000, 1), exact.added)
        assertThrows(IllegalArgumentException::class.java) { runTrace(baseline = -1) }
        assertThrows(IllegalArgumentException::class.java) { runTrace(memory = Memory(1, -1, 2)) }
    }

    @Test fun truncatedWorkloadsCannotYieldAReport() {
        assertThrows(IllegalArgumentException::class.java) { runTrace(light = 5 * second - 1) }
        assertThrows(IllegalArgumentException::class.java) { runTrace(linked = 10 * second - 1) }
        assertThrows(IllegalArgumentException::class.java) { runTrace(orbit = 10 * minute - 1) }
    }

    @Test fun malformedSamplesAndMissingThermalCoverageFailClosed() {
        val bad = listOf(Frame(1, 0), Frame(1, 2), Frame(10 * minute + 1, 1))
        for (frame in bad) {
            assertThrows(IllegalArgumentException::class.java) { runTrace(frames = sequenceOf(frame)) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runTrace(frames = sequenceOf(Frame(2, 1), Frame(1, 1)))
        }
        assertThrows(IllegalArgumentException::class.java) { runTrace(samples = heat.drop(1)) }
        assertThrows(IllegalArgumentException::class.java) { runTrace(samples = heat.reversed()) }
        assertThrows(IllegalArgumentException::class.java) { runTrace(samples = listOf(Heat(0, -1)) + heat) }
        assertThrows(IllegalArgumentException::class.java) { runTrace(samples = heat + Heat(10 * minute + 1, 0)) }
    }
}
