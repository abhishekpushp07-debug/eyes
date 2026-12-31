package studio.benchmark

import studio.apps.files.doc.PageBudget
import studio.apps.files.doc.PageLimit
import studio.benchmark.StressBenchmark.Charges
import studio.benchmark.StressBenchmark.EndSample
import studio.benchmark.StressBenchmark.Route
import studio.benchmark.StressBenchmark.Run
import studio.benchmark.StressBenchmark.Tier
import studio.benchmark.StressBenchmark.Trace
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PoolKind
import studio.platform.memory.PressureLevel
import studio.stress.StressWorkload

// No picture loads in this fixture. Model an unreported pin just before the last refund.
private fun papers(tier: Tier, steps: MutableList<String>): Charges {
    val owner = MemoryBudget(DeviceTier.valueOf(tier.name))
    val limit = PageLimit.valueOf(tier.name)
    var cache: PageBudget<Int>? = null
    val pages = object : Pool {
        override val name = PoolKind.DRAWN_PAGES.id
        override fun bytes() = cache?.bytes() ?: 0L
        override fun trim(toBytes: Long) {
            cache?.trim(toBytes)
        }
    }
    var pin = 0L
    var offline = false
    val outage = IllegalStateException("missing meter")
    owner.register(pages)
    owner.register(object : Pool {
        override val name = PoolKind.DECODED_PACKS.id
        override fun bytes() = if (offline) throw outage else pin
        override fun trim(toBytes: Long) = Unit
    })
    for ((i, paper) in StressWorkload(listOf(0)).papers.take(20).withIndex()) {
        val heights = intArrayOf(i + 1, Int.MAX_VALUE, paper.ordinal + 1)
        val offsets = heights.runningFold(0L) { top, height -> top + height }
        val live = mutableSetOf<Int>()
        val doc = PageBudget<Int>(limit, heights, owner.shareBytes(PoolKind.DRAWN_PAGES),
            { bytes, draw -> owner.tryGrow(pages, bytes, draw) }, { 8L }, { check(live.remove(it)) },
            owner::sampleBeforeRefund)
        cache = doc
        doc.viewport(1..1, { 8L }) {
            check(live.add(it))
            it
        }
        check(doc.bytes() == minOf(limit.count, heights.size) * 8L)
        owner.onPressure(PressureLevel.CRITICAL)
        check(live == setOf(1) && doc[1] == 1 && doc.bytes() == 8L)
        if (i == 19) {
            pin = owner.hardBytes - 7
            offline = true
            check(runCatching { doc.close() }.exceptionOrNull() === outage)
            check(doc.bytes() == 8L && doc[1] == 1 && doc.extentPx == offsets.last())
            offline = false
        }
        doc.close()
        check(doc.bytes() == 0L && live.isEmpty())
        check(doc.extentPx == offsets.last() && offsets.indices.all { doc.topPx(it) == offsets[it] })
        steps.add("paper$i")
    }
    pin = 0
    val end = owner.check()
    check(end.requestStills && end.dropBackdrops)
    return Charges(0, 0, end.remainingBytes, owner.peakBytes)
}

// Synthetic host. Each block is one original run. Phone and run aliases belong to this host.
private fun capture(label: String, id: String, tier: Tier, chatNs: Long, base: Long) {
    val run = Run(tier, tier == Tier.Lite)
    val traces = Route.entries.map { route ->
        val n = route.ordinal
        val steps = mutableListOf<String>()
        val charges = when (route) {
            Route.PAPERS -> papers(tier, steps)
            Route.BOARD -> Charges(0, 0, 0, 0)
            Route.SEARCH -> null
            else -> Charges(6, 80, 7, 18)
        }
        val end = EndSample(run, route, base + n, charges)
        val frames = List(18) { base } + listOf(Long.MAX_VALUE, chatNs + n)
        val reveal = if (route == Route.AUDIO) 60_000_000_000L else null
        val observed = if (route == Route.PAPERS) steps else route.milestones
        Trace(run, route, observed, frames, end.pssBytes, reveal, end)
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
