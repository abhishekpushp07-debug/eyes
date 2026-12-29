package studio.script.compiler.report

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

/** What a condition can be on the roads that lead to it. Both false means that no road leads there. */
internal data class Reach(
    val holds: Boolean,
    val fails: Boolean,
)

/**
 * Which of a few flags can be set together. A [watched] flag is a bit and a state is a number, so a set of states is small. Everything
 * this does not know, such as any other flag, counts as possible: a road is called closed only when it is.
 */
internal class RoadStates(
    private val watched: List<FlagId>,
) {
    private var states: Set<Int> = setOf(NONE)

    /** The states at the end of the last episode go into the next one. */
    fun play(
        ops: List<Op>,
        interactions: List<InteractionDef>,
        seen: (Int, Reach) -> Unit,
    ) {
        val waiting = mutableMapOf<Int, Set<Int>>()
        val ends = mutableSetOf<Int>()
        val loose = mutableListOf<InteractionDef>()
        var here = states
        for ((pc, op) in ops.withIndex()) {
            here = here + waiting.remove(pc).orEmpty()
            loose.retainAll { it.waitsAt(pc) }
            when (op) {
                is Op.Ask -> {
                    val def = interactions[op.interaction]
                    if (def.resolve == Resolution.OPTIONAL) loose.add(def)
                    here = here.after(def)
                }

                is Op.JumpUnless -> {
                    // An open question can still be answered on the way here.
                    here = loose.fold(here) { now, def -> now.after(def) }
                    val holds = here.filterTo(mutableSetOf()) { op.expr.allows(it, true) }
                    val fails = here.filterTo(mutableSetOf()) { op.expr.allows(it, false) }
                    seen(pc, Reach(holds.isNotEmpty(), fails.isNotEmpty()))
                    waiting[op.to] = waiting[op.to].orEmpty() + fails
                    here = holds
                }

                is Op.Jump -> {
                    waiting[op.to] = waiting[op.to].orEmpty() + here
                    here = emptySet()
                }

                is Op.Lock -> {
                    if (op.endsEpisode) {
                        ends += here
                        here = emptySet()
                    }
                }

                else -> {
                    continue
                }
            }
        }
        states = loose.fold(ends + here + waiting.values.flatten()) { now, def -> now.after(def) }
    }

    private fun InteractionDef.waitsAt(pc: Int): Boolean = pc < (closesAt ?: return true)

    private fun Set<Int>.after(def: InteractionDef): Set<Int> {
        val proof = def.present == Presentation.PROOF
        val (wrong, right) = def.options.partition { it.result == ChoiceResult.WRONG }
        val again = def.resolve == Resolution.RETRY && !proof
        val settles = if (again || (proof && def.resolve != Resolution.COMMIT)) right else def.options
        // A mistake that may be made again leaves its flags, in any number and order.
        val before = if (again) wrong.fold(this) { now, option -> now + now.with(option) } else this
        val answered = settles.flatMapTo(mutableSetOf()) { before.with(it) }
        return if (proof || settles.isEmpty() || def.resolve == Resolution.OPTIONAL) answered + before else answered
    }

    private fun Set<Int>.with(option: OptionDef): Set<Int> {
        val set = option.flags.fold(NONE) { bits, flag -> bits or flag.bit() }
        return if (set == NONE) this else mapTo(mutableSetOf()) { it or set }
    }

    private fun FlagExpr.allows(
        state: Int,
        value: Boolean,
    ): Boolean {
        val known = terms.filter { it.flag in watched }
        val holds = known.all { (state and it.flag.bit() != NONE) != it.negated }
        return if (value) holds else !holds || known.size < terms.size
    }

    private fun FlagId.bit(): Int = watched.indexOf(this).let { if (it < NONE) NONE else ONE shl it }

    private companion object {
        const val NONE = 0
        const val ONE = 1
    }
}
