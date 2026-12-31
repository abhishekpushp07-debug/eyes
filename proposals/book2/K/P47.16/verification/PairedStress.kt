package studio.benchmark

import studio.benchmark.StressBenchmark.Charges
import studio.benchmark.StressBenchmark.EndSample
import studio.benchmark.StressBenchmark.Route
import studio.benchmark.StressBenchmark.Run
import studio.benchmark.StressBenchmark.Tier
import studio.benchmark.StressBenchmark.Trace

// Synthetic host. Each block is one original run. Phone and run aliases belong to this host.
private fun capture(label: String, id: String, tier: Tier, chatNs: Long, base: Long) {
    val run = Run(tier, tier == Tier.Lite)
    val traces = Route.entries.map { route ->
        val n = route.ordinal
        val charges = when (route) {
            Route.BOARD -> Charges(0, 0, 0, 0)
            Route.SEARCH -> null
            else -> Charges(6, 80, 7, 18)
        }
        val end = EndSample(run, route, base + n, charges)
        val frames = List(18) { base } + listOf(Long.MAX_VALUE, chatNs + n)
        val reveal = if (route == Route.AUDIO) 60_000_000_000L else null
        Trace(run, route, route.milestones, frames, end.pssBytes, reveal, end)
    }
    println(listOf(label, "Neutral", "14", "a".repeat(40), "2026-12-31", tier, id, run.lighter).joinToString("\t"))
    for (row in StressBenchmark.summarize(run, traces.reversed())) {
        val end = traces.single { it.route == row.route }.end
        check(row.run === run && end.run === run && row.charges == end.charges)
        val charges = end.charges?.run { "$pictureBytes,$picturePeakBytes,$poolBytes,$poolPeakBytes" }
        println(listOf(row.route.key, row.frameCount, row.p50Ns, row.p95Ns, row.p99Ns, row.endPssBytes,
            row.withinBudget, row.reportMs, end.route.key, end.pssBytes, charges).joinToString(" "))
    }
    println()
}

fun main() {
    capture("Entry", "L1", Tier.Lite, 16_600_001, 100)
    capture("Everyday", "R2", Tier.Reference, 8_300_001, 200)
    capture("Entry", "F1", Tier.Floor, 16_600_001, 300)
    capture("Everyday", "F2", Tier.Floor, 16_599_999, 400)
    capture("Everyday", "M2", Tier.Mid, 16_600_001, 500)
}
