package studio.sim

import java.util.Collections

/** P35.16 proposal. The simulator owns observation. The independent plan owns coverage. */
internal object SeasonCampaign {
    const val RUNS = 24_000
    const val LIMIT_NS = 120_000_000_000L
    enum class Policy { POINTING, PHRASES, SETS, CASES, TIMEOUTS, FALLBACKS }
    enum class End { LAST_LINE, FAULT, DEAD_END, SOFT_LOCK, STOPPED }

    data class Pack(val id: String, val conditions: Map<String, String>)
    data class Episode(
        val pack: String,
        val bound: Boolean,
        val policies: Set<Policy>,
        val carryIn: String,
        val carryOut: String,
        val hits: Set<String>,
        val end: End,
        val ruleViolations: Int,
        val road: String? = null,
    )
    data class Season(val seed: Long, val fromFirstNotice: Boolean, val episodes: List<Episode>)
    data class Summary(
        val pack: String,
        val distinct: Int,
        val common: List<Pair<String, Int>>,
        val unreached: Map<String, String>,
    )
    data class Report(val episodes: List<Summary>, val roads: Map<String, Int>, val elapsedNs: Long) {
        fun share(road: String): Double = roads.getValue(road).toDouble() / RUNS
    }

    /** Emit one season per seed in Campaign.observe order, including incomplete seasons. */
    fun measure(
        schedule: List<Long>,
        packs: List<Pack>,
        roads: Set<String>,
        initialCarry: String,
        nanoTime: () -> Long = System::nanoTime,
        campaign: ((Season) -> Unit) -> Unit,
    ): Report {
        val seeds = schedule.toList()
        val plan = packs.map { it.copy(conditions = it.conditions.toMap()) }
        val counts = roads.associateWith { 0 }.toSortedMap()
        require(seeds.size == RUNS && seeds.toSet().size == RUNS) { "expected $RUNS independent seeds" }
        require(initialCarry.isNotBlank())
        require(plan.size == 6 && plan.map { it.id }.distinct().size == 6)
        require(counts.size == 3 && counts.none { it.key.isBlank() })
        require(plan.any { it.conditions.isNotEmpty() })
        require(plan.all { p -> p.id.isNotBlank() && p.conditions.all { it.key.isNotBlank() } })
        val missed = plan.map { it.conditions.toSortedMap() }
        val carries = List(plan.size) { mutableMapOf<String, Int>() }
        var index = 0
        var emissions = 0
        val start = nanoTime()
        campaign { run ->
            // A caught error must poison the batch, even if the caller retries the same seed.
            emissions++
            require(index < RUNS) { "extra season" }
            require(emissions == index + 1) { "prior season rejected" }
            val seed = seeds[index]
            require(run.seed == seed && run.fromFirstNotice && run.episodes.size == 6) {
                "invalid season at index=$index seed=$seed end=${run.episodes.lastOrNull()?.end}"
            }
            var previous = initialCarry
            for ((i, pack) in plan.withIndex()) {
                val e = run.episodes[i]
                require(e.pack == pack.id && e.bound && e.end == End.LAST_LINE && e.ruleViolations == 0 &&
                    Policy.entries.all { it in e.policies } &&
                    e.carryIn == previous && e.carryOut.isNotBlank() && pack.conditions.keys.containsAll(e.hits) &&
                    (if (i == 4) e.road != null && e.road in counts else e.road == null)
                ) { "invalid observation at index=$index seed=$seed episode=${i + 1} end=${e.end}" }
                previous = e.carryOut
                carries[i].merge(previous, 1, Int::plus)
                for (id in e.hits) missed[i].remove(id)
                if (e.road != null) counts.merge(e.road, 1, Int::plus)
            }
            index++
        }
        require(index == RUNS && emissions == index) { "received $index of $RUNS seasons from $emissions emissions" }
        val summary = plan.mapIndexed { i, pack ->
            require(missed[i].values.none { it.isBlank() }) { "missing condition in episode ${i + 1}" }
            val common = carries[i].entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .take(20).map { it.toPair() }
            Summary(pack.id, carries[i].size, java.util.List.copyOf(common), Collections.unmodifiableMap(missed[i]))
        }
        val elapsed = nanoTime() - start
        require(elapsed > 0) { "nonpositive duration ($elapsed ns)" }
        require(elapsed < LIMIT_NS) { "campaign took $elapsed ns, profile before considering a new limit" }
        return Report(java.util.List.copyOf(summary), Collections.unmodifiableMap(counts), elapsed)
    }
}
