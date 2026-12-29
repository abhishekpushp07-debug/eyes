package studio.benchmark

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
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
