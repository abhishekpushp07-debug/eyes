package studio.sim.route

/** One serialized owner per edited episode. Keys survive line shifts and distinguish branch arms. */
public class ReachOnSave {
    public data class Site(val key: Int, val line: Int, val condition: String, val branch: Boolean = false) {
        init {
            require(line > 0 && condition.isNotBlank())
            require(condition.none { it.isISOControl() || it == '\u2028' || it == '\u2029' })
        }
    }

    // Include the incoming edge's hits, even if its destination was seen before.
    public data class Step<S : Any>(val state: S, val hits: Set<Int>)
    public data class Report(val frames: Int, val reached: Set<Int>?, val warnings: List<String>)

    private var previous: Map<Int, Boolean>? = null

    /** Null means superseded. An incomplete exploration never replaces the comparison baseline. */
    public fun <C : Any, S : Any, I : Any> check(
        sites: List<Site>,
        carries: List<C>,
        maxFrames: Int,
        start: (C) -> Step<S>,
        moves: (S) -> List<I>,
        advance: (S, I) -> Step<S>,
        isCurrent: () -> Boolean,
    ): Report? {
        require(maxFrames >= 0)
        val keys = sites.mapTo(mutableSetOf()) { it.key }
        require(keys.size == sites.size)
        val reached = mutableSetOf<Int>()
        var frames = 0
        fun unknown(reason: String): Report? {
            if (!isCurrent()) return null
            return Report(frames, null, listOf("Warning: reach unknown ($reason). Run the full campaign."))
        }

        if (carries.isEmpty()) return unknown("no cached carries")
        for (carry in carries.distinct()) {
            val pending = ArrayDeque<S>()
            val seen = mutableSetOf<S>()
            fun record(step: Step<S>) {
                frames++
                require(keys.containsAll(step.hits))
                reached.addAll(step.hits)
                if (seen.add(step.state)) pending.addLast(step.state)
            }
            if (!isCurrent()) return null
            if (frames == maxFrames) return unknown("frame limit")
            record(start(carry))
            while (pending.isNotEmpty()) {
                if (!isCurrent()) return null
                val state = pending.removeFirst()
                for (input in moves(state)) {
                    if (!isCurrent()) return null
                    if (frames == maxFrames) return unknown("frame limit")
                    record(advance(state, input))
                }
            }
        }

        val next = sites.associate { it.key to (it.key in reached) }
        val warnings = sites.mapNotNull { site ->
            val hit = next.getValue(site.key)
            val old = previous?.get(site.key)
            if (hit == old || (previous == null && hit)) return@mapNotNull null
            val kind = if (site.branch) "branch at line" else "line"
            val status = if (hit) "newly reachable" else "unreachable"
            "Warning: $kind ${site.line} $status for cached carries (${site.condition}). Run the full campaign."
        }
        if (!isCurrent()) return null
        previous = next
        return Report(frames, reached, warnings)
    }
}
