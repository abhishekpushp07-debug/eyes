package studio.benchmark

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import studio.benchmark.StressBenchmark.Charges
import studio.benchmark.StressBenchmark.EndSample
import studio.benchmark.StressBenchmark.Route
import studio.benchmark.StressBenchmark.Run
import studio.benchmark.StressBenchmark.Tier
import studio.benchmark.StressBenchmark.Trace
import studio.benchmark.StressBenchmark.summarize

class StressBenchmarkTest {
    private val run = Run(Tier.Lite, true)
    private fun traces(source: Run, frames: List<Long> = listOf(1L)) = Route.entries.map {
        Trace(source, it, it.milestones, frames, 100L + it.ordinal, if (it == Route.AUDIO) 60_000_000_000L else null)
    }

    @Test fun exactKeysAndActions() {
        val keys = "stressChatP95Ms stressBoardMs stressSearchMs stressPapersMs stressSceneMs stressAudioMs"
        assertEquals(keys.split(' '), Route.entries.map { it.key })
        assertEquals(listOf("thread0-row3049", "thread0-row0", "thread0-row3049"), Route.CHAT.milestones)
        assertEquals(listOf("board-pins300", "picker"), Route.BOARD.milestones)
        assertEquals(listOf("all-t0", "all-r9", "all-extra39n49"), Route.SEARCH.milestones)
        assertEquals((0..19).map { "paper$it" }, Route.PAPERS.milestones)
        assertEquals(List(10) { listOf("open-scene0", "close-scene0") }.flatten(), Route.SCENE.milestones)
        assertEquals(listOf("start-reveal", "finish-minute"), Route.AUDIO.milestones)
    }

    @Test fun nearestRankAndMemoryStayPerRoute() {
        val rows = traces(run).map { trace ->
            trace.copy(framesNs = (101L downTo 1L).map { it + 1000L * trace.route.ordinal })
        }
        for (result in summarize(run, rows.reversed())) {
            val n = result.route.ordinal
            assertEquals(101, result.frameCount)
            assertEquals(51L + 1000L * n, result.p50Ns)
            assertEquals(96L + 1000L * n, result.p95Ns)
            assertEquals(100L + 1000L * n, result.p99Ns)
            assertEquals(100L + n, result.endPssBytes)
            assertNull(result.charges)
        }
        val last = List(19) { 1L } + Long.MAX_VALUE
        assertEquals(1L, summarize(run, traces(run, last)).first().p95Ns)
        assertEquals(Long.MAX_VALUE, summarize(run, traces(run, last)).first().p99Ns)
    }

    @Test fun chatUsesExactInclusiveLimitsAndNeverScoresMissingBudgets() {
        for (tier in Tier.entries) {
            val source = Run(tier, tier == Tier.Lite)
            val edge = if (tier == Tier.Reference) 8_300_000L else 16_600_000L
            for (delta in -1..1) {
                val rows = summarize(source, traces(source, listOf(edge + delta)))
                for (row in rows) {
                    if (row.route == Route.CHAT && tier != Tier.Mid) {
                        assertEquals(delta <= 0, row.withinBudget)
                        assertEquals((edge + delta).toBigDecimal().movePointLeft(6).toPlainString(), row.reportMs)
                    } else {
                        assertNull(row.withinBudget)
                        assertNull(row.reportMs)
                    }
                }
            }
        }
        val wrong = Run(Tier.Lite, false)
        assertFailsWith<IllegalArgumentException> { summarize(wrong, traces(wrong)) }
    }

    @Test fun everyRouteAndEveryMilestoneMustBelongToThisRun() {
        val rows = traces(run)
        for (row in rows) {
            val rest = rows - row
            assertFailsWith<IllegalArgumentException> { summarize(run, rest) }
            assertFailsWith<IllegalArgumentException> { summarize(run, rows + row) }
            val other = row.copy(run = Run(Tier.Lite, true))
            assertFailsWith<IllegalArgumentException> { summarize(run, rest + other) }
            for (i in row.milestones.indices) {
                val steps = row.milestones.toMutableList()
                steps.removeAt(i)
                assertFailsWith<IllegalArgumentException> { summarize(run, rest + row.copy(milestones = steps)) }
            }
        }
    }

    @Test fun aCopiedReadingCannotMoveToAnotherRunOfTheSameTierAndMode() {
        val rows = traces(run)
        val old = traces(Run(run.tier, run.lighter))
        for (row in rows) {
            val stale = old.single { it.route == row.route }.copy(run = run)
            assertFailsWith<IllegalArgumentException> { summarize(run, rows - row + stale) }
        }
    }

    @Test fun relabellingTheActionsCannotMoveEndMemoryToAnotherRoute() {
        val rows = traces(run)
        for (row in rows) for (other in rows) {
            if (row.route == other.route) continue
            val stale = other.copy(route = row.route, milestones = row.milestones, revealNs = row.revealNs)
            assertFailsWith<IllegalArgumentException> { summarize(run, rows - row + stale) }
        }
    }

    @Test fun replacingProcessPssWithAPositiveCacheChargeCannotReuseTheSample() {
        val rows = traces(run)
        for (row in rows) {
            val replaced = row.copy(endPssBytes = 288)
            assertFailsWith<IllegalArgumentException> { summarize(run, rows - row + replaced) }
        }
    }

    @Test fun registeredChargesAndLifetimePeaksRemainSeparateFromProcessPss() {
        val rows = traces(run, listOf(16_600_001)).map { row ->
            val n = row.route.ordinal
            val charges = Charges(288L + n, 545L + n, 320L + n, 352L + n)
            row.copy(end = EndSample(run, row.route, row.endPssBytes, charges))
        }
        val result = summarize(run, rows.reversed())
        for (row in rows) {
            val summary = result.single { it.route == row.route }
            assertEquals(row.endPssBytes, summary.endPssBytes)
            assertEquals(row.end.charges, summary.charges)
            assertEquals(if (row.route == Route.CHAT) "16.600001" else null, summary.reportMs)
        }
        val row = rows.first()
        for (charges in listOf(Charges(0, 0, 0, 0), Charges(0, 545, 0, 352),
            Charges(288, 288, 288, Long.MAX_VALUE), Charges(0, 0, Long.MAX_VALUE, Long.MAX_VALUE))) {
            val changed = row.copy(end = EndSample(run, row.route, row.endPssBytes, charges))
            assertEquals(charges, summarize(run, rows - row + changed).last().charges)
        }
    }

    @Test fun inconsistentAccountingCannotReplaceMissingProcessEvidence() {
        val rows = traces(run)
        val row = rows.last()
        val good = Charges(288, 545, 320, 352)
        for (bad in listOf(good.copy(pictureBytes = -1), good.copy(pictureBytes = 321),
            good.copy(picturePeakBytes = 287), good.copy(poolBytes = -1), good.copy(poolPeakBytes = 319))) {
            val invalid = row.copy(end = EndSample(run, row.route, row.endPssBytes, bad))
            assertFailsWith<IllegalArgumentException> { summarize(run, rows - row + invalid) }
        }
        val missing = row.copy(endPssBytes = 0, end = EndSample(run, row.route, 0, good))
        assertFailsWith<IllegalArgumentException> { summarize(run, rows - row + missing) }
    }

    @Test fun rejectInvalidFramesMemoryAndShortOrMissingReveal() {
        val rows = traces(run)
        for (row in rows) {
            val bad = listOf(row.copy(framesNs = emptyList()), row.copy(framesNs = listOf(1, 0)),
                row.copy(framesNs = listOf(-1)), row.copy(endPssBytes = 0), row.copy(endPssBytes = -1),
                row.copy(revealNs = 59_999_999_999L), row.copy(revealNs = if (row.revealNs == null) 1L else null))
            for (invalid in bad) {
                assertFailsWith<IllegalArgumentException> { summarize(run, rows - row + invalid) }
            }
        }
    }
}
