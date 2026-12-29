package studio.sim.route

internal data class FlagSite(val flag: String, val episode: Int, val line: Int)

// Terms in source order, with flags sampled at the branch, before subsequent writes.
internal data class GuardCheck(val terms: Map<String, Boolean>, val flags: Set<String>)

internal data class Arrival<S : Any>(
    val state: S,
    val revealed: Set<Int>,
    val checks: Map<Int, GuardCheck> = emptyMap(),
)

// A pinned authoring view. S has exact continuation equality. A reveal belongs to the incoming edge.
internal class RoutePack<I : Any, C : Any, S : Any>(
    val campaign: List<C>,
    val setters: List<FlagSite>,
    val start: (C) -> Arrival<S>,
    val moves: (S) -> List<I>,
    val advance: (S, I) -> Arrival<S>,
    val maxFrames: Int = 50_000,
)

internal sealed interface RouteResult<out I, out C> {
    val visited: Int

    data class Found<I, C>(val inputs: List<I>, val carry: C, override val visited: Int) : RouteResult<I, C>

    data class Blocked(
        val condition: String,
        val needs: List<FlagSite>,
        override val visited: Int,
        val limited: Boolean = false,
    ) : RouteResult<Nothing, Nothing>
}

internal object RouteFinder {
    fun <I : Any, C : Any, S : Any> to(pack: RoutePack<I, C, S>, line: Int, past: C?): RouteResult<I, C> {
        if (line <= 0) return RouteResult.Blocked("Expected a positive line", emptyList(), 0)
        val carries = if (past != null) listOf(past) else {
            pack.campaign.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
        }
        if (carries.isEmpty()) return RouteResult.Blocked("Supply a starting carry", emptyList(), 0)

        var visited = 0
        var frames = 0
        var closest: GuardCheck? = null
        var missing: Set<String>? = null
        fun limit() = RouteResult.Blocked("Search limit reached. Reachability unknown.", emptyList(), visited, true)

        for (carry in carries) {
            val queue = ArrayDeque<S>()
            val parents = mutableMapOf<S, Pair<S, I>?>()
            fun arrive(frame: Arrival<S>, via: Pair<S, I>?): RouteResult.Found<I, C>? {
                frames++
                val fresh = frame.state !in parents
                if (fresh) visited++
                if (line in frame.revealed) {
                    val inputs = mutableListOf<I>()
                    var link = via
                    while (link != null) {
                        inputs += link.second
                        link = parents[link.first]
                    }
                    inputs.reverse()
                    return RouteResult.Found(inputs, carry, visited)
                }
                frame.checks[line]?.let { guard ->
                    val absent = guard.terms.filter { (name, needed) -> (name in guard.flags) != needed }.keys
                    if (absent.isNotEmpty() && absent.size < (missing?.size ?: Int.MAX_VALUE)) {
                        closest = guard
                        missing = absent
                    }
                }
                if (fresh) {
                    parents[frame.state] = via
                    queue.addLast(frame.state)
                }
                return null
            }

            if (frames >= pack.maxFrames) return limit()
            arrive(pack.start(carry), null)?.let { return it }
            while (queue.isNotEmpty()) {
                val state = queue.removeFirst()
                for (input in pack.moves(state)) {
                    if (frames >= pack.maxFrames) return limit()
                    arrive(pack.advance(state, input), state to input)?.let { return it }
                }
            }
        }

        val guard = closest ?: return RouteResult.Blocked("No observed reveal for line $line", emptyList(), visited)
        val condition = buildString {
            for ((name, needed) in guard.terms) {
                if (!needed) append('-') else if (isNotEmpty()) append('+')
                append(name)
            }
        }
        return RouteResult.Blocked(condition, pack.setters.filter { it.flag in missing.orEmpty() }, visited)
    }
}
