package studio.benchmark

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.benchmark.ClipBenchmark.Run
import studio.benchmark.ClipBenchmark.Seek
import studio.benchmark.ClipBenchmark.Tier
import studio.benchmark.ClipBenchmark.compare
import studio.benchmark.ClipBenchmark.requests

class ClipBenchmarkTest {
    private val seeks = requests(500, 23L).map { Seek(it, it, 150_000_000) }
    private val ordinary = Run(
        phone = 2, run = 12, build = 1, tier = Tier.Reference,
        firstMovingNs = 300_000_000, seeks = seeks,
        stepFrom = 13, stepPrinted = 12, stepNs = 100_000_000,
        playbackSeconds = 60, dropped = 3,
        beforePssKiB = 500, openPssKiB = 900, closedPssKiB = 498,
        playAndStepSeconds = 600, startChargePermille = 850, endChargePermille = 842,
        startDeciC = 260, peakDeciC = 292,
        coldToFilmNs = 502_000_000, skipToLockNs = 20_000_000,
    )
    private val entry = ordinary.copy(
        phone = 1, run = 11, tier = Tier.Floor, firstMovingNs = 600_000_000,
        seeks = seeks.map { it.copy(elapsedNs = 300_000_000) }, stepNs = 200_000_000,
    )

    private fun rows(run: Run) = compare(500, 23L, 12, entry, run).getValue("Everyday").rows

    @Test fun limitsAndPlan() {
        val reports = compare(500, 23L, 12, entry, ordinary)
        val plan = File(System.getProperty("plan")).readText()
        val keys = listOf("firstFrameMs", "seekMs", "stepBackMs", "droppedPerMin", "wrongSeeksOf50")
        for ((name, caps) in mapOf("Entry" to listOf(600L, 300L, 200L), "Everyday" to listOf(300L, 150L, 100L))) {
            val report = reports.getValue(name)
            val limits = caps + listOf(3L, 0L)
            assertEquals(limits, keys.map { report.rows.getValue(it).maximum })
            assertEquals(limits, keys.map { report.rows.getValue(it).value })
            assertTrue(keys.all { report.rows.getValue(it).withinTarget == true })
            assertTrue(report.rows.keys.all { it in plan })
            assertTrue((listOf(report.trace.tier.name) + caps).joinToString(" ") in plan.replace(Regex("\\s+"), " "))
        }
    }

    @Test fun oneOverAndWorstSeek() {
        val slow = ordinary.copy(
            firstMovingNs = 300_000_001, stepNs = 100_000_001, dropped = 4,
            seeks = seeks.dropLast(1) + seeks.last().copy(elapsedNs = 150_000_001),
        )
        val report = rows(slow)
        for (name in listOf("firstFrameMs", "seekMs", "stepBackMs", "droppedPerMin")) {
            assertEquals(false, report.getValue(name).withinTarget)
        }
        assertEquals(151L, report.getValue("seekMs").value)
        assertEquals(9_223_372_036_855L, rows(ordinary.copy(firstMovingNs = Long.MAX_VALUE))["firstFrameMs"]?.value)
    }

    @Test fun failedExactFramesAreNeverFast() {
        val bad = seeks.mapIndexed { i, seek ->
            when (i) {
                0 -> seek.copy(printed = (seek.requested + 1) % 500)
                49 -> seek.copy(printed = null)
                else -> seek
            }
        }.toMutableList()
        val run = ordinary.copy(seeks = bad, stepPrinted = 13)
        val report = compare(500, 23L, 12, entry, run).getValue("Everyday")
        bad.clear()
        assertEquals(50, report.trace.seeks.size)
        assertEquals(2L, report.rows.getValue("wrongSeeksOf50").value)
        for (key in listOf("wrongSeeksOf50", "seekMs", "stepBackMs")) {
            assertEquals(false, report.rows.getValue(key).withinTarget)
        }
        assertNull(report.rows.getValue("seekMs").value)
        assertNull(report.rows.getValue("stepBackMs").value)
    }

    @Test fun unsupportedTiersKeepUnscoredTimes() {
        for (tier in listOf(Tier.Lite, Tier.Mid)) {
            val report = rows(ordinary.copy(tier = tier))
            for (name in listOf("firstFrameMs", "seekMs", "stepBackMs")) {
                assertNull(report.getValue(name).withinTarget)
                assertTrue(report.getValue(name).value!! > 0)
            }
            assertEquals(true, report.getValue("wrongSeeksOf50").withinTarget)
            assertEquals(true, report.getValue("droppedPerMin").withinTarget)
        }
    }

    @Test fun rawDeltasAndUnbudgetedTimings() {
        val report = rows(ordinary)
        assertEquals(11, report.size)
        val expected = mapOf(
            "openDeltaKiB" to 400L, "closedDeltaKiB" to -2L, "chargeDropPermille" to 8L,
            "peakRiseDeciC" to 32L, "coldToFilmMs" to 502L, "skipToLockMs" to 20L,
        )
        expected.forEach { (key, value) ->
            assertEquals(value, report.getValue(key).value)
            assertNull(report.getValue(key).withinTarget)
        }
    }

    @Test fun seededRequestsAndWholeSample() {
        assertEquals((0..49).toSet(), requests(50, 9L).toSet())
        assertEquals(50, requests(500, 23L).distinct().size)
        assertTrue(requests(500, 23L) != requests(500, 24L))
        for (bad in listOf(49, 90_001, Int.MAX_VALUE)) {
            assertFailsWith<IllegalArgumentException> { requests(bad, 0L) }
        }
        for (bad in listOf(seeks.drop(1), seeks + seeks.first(), seeks.reversed(), List(50) { seeks.first() })) {
            assertFailsWith<IllegalArgumentException> { rows(ordinary.copy(seeks = bad)) }
        }
    }

    @Test fun invalidContextsAndIntervals() {
        for (bad in listOf(
            ordinary.copy(phone = 1), ordinary.copy(run = 11), ordinary.copy(build = 2),
            ordinary.copy(firstMovingNs = 0), ordinary.copy(stepNs = -1), ordinary.copy(stepFrom = 12),
            ordinary.copy(seeks = seeks.dropLast(1) + seeks.last().copy(elapsedNs = 0)),
            ordinary.copy(playbackSeconds = 59), ordinary.copy(dropped = -1), ordinary.copy(openPssKiB = 0),
            ordinary.copy(playAndStepSeconds = 601), ordinary.copy(endChargePermille = 851),
            ordinary.copy(startChargePermille = 1001), ordinary.copy(peakDeciC = 259),
            ordinary.copy(coldToFilmNs = -1), ordinary.copy(skipToLockNs = 0),
        )) assertFailsWith<IllegalArgumentException> { rows(bad) }
        assertFailsWith<IllegalArgumentException> { compare(500, 23L, 499, entry, ordinary) }
    }
}
