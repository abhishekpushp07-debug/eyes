package studio.benchmark

import java.math.BigDecimal

/** Synthetic plan and sample reduction for one run on one phone. No collector. */
internal object StressBenchmark {
    enum class Tier(val chatLimitNs: Long?) {
        Lite(16_600_000), Floor(16_600_000), Mid(null), Reference(8_300_000),
    }

    enum class Route(val key: String, vararg steps: String) {
        CHAT("stressChatP95Ms", "thread0-row3049", "thread0-row0", "thread0-row3049"),
        BOARD("stressBoardMs", "board-pins300", "picker"),
        SEARCH("stressSearchMs", "all-t0", "all-r9", "all-extra39n49"),
        PAPERS("stressPapersMs", *Array(20) { "paper$it" }),
        SCENE("stressSceneMs", *Array(20) { if (it % 2 == 0) "open-scene0" else "close-scene0" }),
        AUDIO("stressAudioMs", "start-reveal", "finish-minute");

        val milestones = buildList { addAll(steps) }
    }

    class Run(val tier: Tier, val lighter: Boolean)

    // The registered pool total includes the entire picture cache once. Each peak has its own sampler.
    data class Charges(
        val pictureBytes: Long,
        val picturePeakBytes: Long,
        val poolBytes: Long,
        val poolPeakBytes: Long,
    )

    class EndSample(val run: Run, val route: Route, val pssBytes: Long, val charges: Charges? = null)

    data class Trace(
        val run: Run,
        val route: Route,
        val milestones: List<String>,
        val framesNs: List<Long>,
        val endPssBytes: Long,
        val revealNs: Long? = null,
        // Preserve the original reading when an existing caller copies or relabels a trace.
        val end: EndSample = EndSample(run, route, endPssBytes),
    )

    data class Summary(
        val run: Run,
        val route: Route,
        val frameCount: Int,
        val p50Ns: Long,
        val p95Ns: Long,
        val p99Ns: Long,
        val endPssBytes: Long,
        val withinBudget: Boolean?,
        val charges: Charges? = null,
    ) {
        // Only scored chat readings have a projection into P47.22. Preserve failures too.
        val reportMs: String? get() = withinBudget?.let { BigDecimal.valueOf(p95Ns, 6).toPlainString() }
    }

    fun summarize(run: Run, traces: List<Trace>): List<Summary> = buildList {
        require(run.tier != Tier.Lite || run.lighter)
        val missing = Route.entries.toMutableSet()
        for ((source, route, steps, frames, bytes, reveal, end) in traces) {
            require(source === run && missing.remove(route))
            require(steps == route.milestones && bytes > 0)
            require(end.run === run && end.route == route && end.pssBytes == bytes)
            end.charges?.let {
                require(it.pictureBytes in 0L..it.poolBytes)
                require(it.picturePeakBytes >= it.pictureBytes && it.poolPeakBytes >= it.poolBytes)
            }
            require(if (route == Route.AUDIO) reveal != null && reveal >= 60_000_000_000L else reveal == null)
            val sorted = frames.sorted()
            require(sorted.isNotEmpty() && sorted.first() > 0)
            fun rank(percent: Int) = sorted[((percent.toLong() * sorted.size - 1) / 100).toInt()]
            val p95 = rank(95)
            val limit = if (route == Route.CHAT) run.tier.chatLimitNs else null
            add(Summary(run, route, sorted.size, rank(50), p95, rank(99), bytes, limit?.let { p95 <= it }, end.charges))
        }
        require(missing.isEmpty())
    }

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.contentEquals(arrayOf("--dry-run")))
        println("DRY RUN ONLY. Keep frame times in ns and final PSS in bytes for each route.")
        for (tier in Tier.entries) {
            val mode = if (tier == Tier.Lite) "lighter" else "standard"
            println("$tier $mode chatP95LimitNs=${tier.chatLimitNs ?: "unscored"}")
        }
        for (route in Route.entries) println("${route.key} ${route.milestones.joinToString(" ")}")
    }
}
