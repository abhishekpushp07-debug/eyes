package studio.benchmark

import java.io.File
import studio.app.film.FilmEdition
import studio.app.film.FilmExit
import studio.app.film.FilmGate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.benchmark.ClipBenchmark.Exit
import studio.benchmark.ClipBenchmark.Opening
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

    private fun Run.observed(
        replay: Boolean = false, exit: FilmExit? = FilmExit.BEGIN_EPISODE,
        skipAt: Long? = 1_000_000_000, exitAt: Long? = 1_010_000_000, lockAt: Long? = 1_020_000_000,
    ) = this to Opening(phone, run, build, replay, skipAt, exit?.let { Exit.valueOf(it.name) }, exitAt, lockAt)

    private val first = entry.observed().second
    private val second = ordinary.observed().second
    private fun rows(run: Run) = rows(run to second)
    private fun rows(sample: Pair<Run, Opening>) =
        compare(500, 23L, 12, entry, sample.first, first, sample.second).getValue("Everyday").rows

    @Test fun automaticSkipAndReplayReachDifferentDestinations() {
        val owner = FilmGate.Host("fixture")
        val film = FilmEdition("v1", "intro", "words", "seen", 10_000)
        fun skip(replay: Boolean): FilmExit? {
            val gate = checkNotNull(owner.open(film, replayRequested = replay))
            assertTrue(gate.canSkip)
            gate.skip()
            return gate.takeExit()
        }
        val start = skip(false)
        assertEquals(FilmExit.BEGIN_EPISODE, start)
        val valid = rows(ordinary.observed(exit = start)).getValue("skipToLockMs")
        assertEquals(20L, valid.value)
        assertNull(valid.withinTarget)
        val exact = ordinary.copy(skipToLockNs = 20_000_001).observed(
            skipAt = 502_000_000, exitAt = 502_000_000, lockAt = 522_000_001,
        )
        assertEquals(21L, rows(exact).getValue("skipToLockMs").value)
        val title = skip(true)
        assertEquals(FilmExit.RETURN_TO_TITLE, title)
        assertFailsWith<IllegalArgumentException>("A replay returned to the title") {
            rows(ordinary.observed(replay = true, exit = title))
        }
    }

    @Test fun responsiveLockCannotSupplyTheMissingExitOrSkip() {
        val gate = checkNotNull(FilmGate.Host("fixture").open(FilmEdition("v1", "intro", "words", "seen", 10_000)))
        assertNull(gate.takeExit())
        assertFailsWith<IllegalArgumentException>("A response alone cannot establish an episode exit") {
            rows(ordinary.observed(exit = gate.takeExit()))
        }
        gate.ended()
        val ended = gate.takeExit()
        assertEquals(FilmExit.BEGIN_EPISODE, ended)
        for (bad in listOf(
            ordinary.observed(skipAt = null, exit = ended),
            ordinary.observed(replay = true),
            ordinary.observed(exit = FilmExit.RETURN_TO_TITLE),
            ordinary.observed(exitAt = null),
            ordinary.observed(lockAt = null),
            ordinary.observed(skipAt = 501_999_999, lockAt = 521_999_999),
            ordinary.observed(exitAt = 999_999_999),
            ordinary.observed(exitAt = 1_020_000_001),
            ordinary.observed(lockAt = 1_020_000_001),
            ordinary to second.copy(phone = 9), ordinary to second.copy(run = 9), ordinary to second.copy(build = 9),
        )) assertFailsWith<IllegalArgumentException> { rows(bad) }
        assertFailsWith<IllegalArgumentException> {
            compare(500, 23L, 12, entry, ordinary, first.copy(exit = Exit.RETURN_TO_TITLE), second)
        }
    }

    @Test fun exportRetainsFullSeedEvenWhenRequestsCoincide() {
        val other = 23L + (1L shl 48)
        assertEquals(requests(500, 23L), requests(500, other))
        val original = compare(500, 23L, 12, entry, ordinary, first, second)
        val changed = compare(500, other, 12, entry, ordinary, first, second)
        for (role in original.keys) assertNotEquals(original.getValue(role), changed.getValue(role))
    }

    @Test fun exportRetainsEachOpeningEvenWhenIntervalsCoincide() {
        val original = compare(500, 23L, 12, entry, ordinary, first, second)
        val later = first.copy(skipAtNs = 1_000_000_001, exitAtNs = 1_010_000_001, lockAtNs = 1_020_000_001)
        val changed = compare(500, 23L, 12, entry, ordinary, later, second)
        assertEquals(original.getValue("Everyday"), changed.getValue("Everyday"))
        assertEquals(original.getValue("Entry").rows, changed.getValue("Entry").rows)
        assertNotEquals(original.getValue("Entry"), changed.getValue("Entry"))
    }

    @Test fun limitsAndPlan() {
        val reports = compare(500, 23L, 12, entry, ordinary, first, second)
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
        val report = compare(500, 23L, 12, entry, run, first, second).getValue("Everyday")
        bad.clear()
        assertEquals(50, report.trace.seeks.size)
        assertEquals(2L, report.rows.getValue("wrongSeeksOf50").value)
        assertEquals(false, report.rows.getValue("wrongSeeksOf50").withinTarget)
        for (key in listOf("seekMs", "stepBackMs")) {
            assertNull(report.rows.getValue(key).value)
            assertNull(report.rows.getValue(key).withinTarget)
        }
    }

    @Test fun pairedRunsWithholdOnlyTheTimingThatMissedItsFrame() {
        val floor = entry.copy(
            seeks = entry.seeks.dropLast(1) + entry.seeks.last().copy(printed = null),
            stepNs = 200_000_001,
        )
        val reference = ordinary.copy(
            seeks = seeks.dropLast(1) + seeks.last().copy(elapsedNs = 150_000_001),
            stepPrinted = null,
        )
        val reports = compare(500, 23L, 12, floor, reference, first, second)
        val keys = listOf("seekMs", "stepBackMs", "wrongSeeksOf50")
        val a = keys.map { reports.getValue("Entry").rows.getValue(it) }
        val b = keys.map { reports.getValue("Everyday").rows.getValue(it) }
        assertEquals(listOf(null, 201L, 1L), a.map { it.value })
        assertEquals(listOf(151L, null, 0L), b.map { it.value })
        assertEquals(listOf(300L, 200L, 0L), a.map { it.maximum })
        assertEquals(listOf(150L, 100L, 0L), b.map { it.maximum })
        assertEquals(listOf(null, false, false), a.map { it.withinTarget })
        assertEquals(listOf(false, null, true), b.map { it.withinTarget })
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
        assertFailsWith<IllegalArgumentException> { compare(500, 23L, 499, entry, ordinary, first, second) }
    }
}
