package studio.script.compiler.road

import studio.kernel.FlagId
import studio.script.model.ir.Op
import java.util.BitSet

/**
 * The few things that decide a [goal]. A flag matters when the goal or a guard before something that matters reads it.
 * Everything else can be answered in any way, and that is why a whole season is a small question.
 */
internal class Matters(
    maps: List<EpisodeMap>,
    goal: Goal,
) {
    val flags: Set<FlagId>
    private val stops = maps.associate { it.number to BitSet() }

    init {
        val found = goal.facts.filterIsInstance<Fact.Holds>().mapTo(mutableSetOf()) { it.flag }
        for (fact in goal.facts) if (fact is Fact.Passed) stops[fact.episode]?.set(fact.op)
        if (goal.op != null) stops[goal.episode]?.set(goal.op)
        do {
            val known = found.size
            for (map in maps) map.ask(found)
        } while (found.size > known)
        flags = found
    }

    private fun EpisodeMap.ask(found: MutableSet<FlagId>) {
        val here = stops.getValue(number)
        for (pc in pack.ops.indices) {
            if (question(pc)?.def?.options.orEmpty().any {
                    it.flags.any(found::contains)
                }
            ) {
                here.set(pc)
            }
        }
        for ((pc, op) in pack.ops.withIndex()) if (op is Op.JumpUnless && decides(this, pc)) found += op.expr.flags
    }

    /** Whether something that matters lies between the parting at [pc] and the meeting. */
    fun decides(
        map: EpisodeMap,
        pc: Int,
    ): Boolean = stops.getValue(map.number).nextSetBit(pc.inc()) in pc..<map.meeting(pc)
}
