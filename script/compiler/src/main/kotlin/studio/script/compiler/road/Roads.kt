package studio.script.compiler.road

import studio.script.model.ir.EpisodePack
import java.math.BigInteger

/**
 * All roads through a season at once. It walks the operations in order with every state that [Matters] can tell apart,
 * so the answer is a proof and not a sample. What a player must hold to give an answer is not asked here: a road that is
 * found has to be played once in the engine, a road that is refused does not exist.
 */
public class Roads(
    season: List<EpisodePack>,
    private val limit: Int = LIMIT,
) {
    private val maps = season.map(::EpisodeMap).sortedBy { it.number }

    public fun find(goal: Goal): Finding {
        val until = maps.filter { it.number <= goal.episode }
        if (until.lastOrNull()?.number != goal.episode) return Finding.Nowhere
        val matters = Matters(until, goal)
        val bits = Bits()
        var states: States = linkedMapOf(BigInteger.ZERO to null)
        var left = limit
        for (map in until) {
            val walk = Walk(map, goal, matters, bits)
            states = walk.from(states, left) ?: return Finding.Unknown
            left -= walk.laid
        }
        for ((state, step) in states) {
            if (goal.test(
                    goal.facts.filterTo(mutableSetOf()) { state and bits.of(it) != BigInteger.ZERO },
                )
            ) {
                return Finding.Road(step.picks())
            }
        }
        return Finding.Nowhere
    }

    public companion object {
        /** States laid down in one search. A season asks for hundreds; more means that a goal hangs on everything. */
        public const val LIMIT: Int = 400_000
    }
}
