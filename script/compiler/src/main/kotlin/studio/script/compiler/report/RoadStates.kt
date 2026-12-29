package studio.script.compiler.report

import studio.kernel.ContactId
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
    private val player: ContactId?,
) {
    private var states: Set<Int> = setOf(NONE)

    /** The states at the end of the last episode go into the next one. */
    fun play(
        ops: List<Op>,
        interactions: List<InteractionDef>,
        seen: (Int, Reach) -> Unit,
    ) {
        val walk = Walk(interactions, seen)
        ops.forEachIndexed(walk::step)
        states = walk.end()
    }

    /** One episode from its first instruction to its last, along all roads at once. */
    private inner class Walk(
        private val interactions: List<InteractionDef>,
        private val seen: (Int, Reach) -> Unit,
    ) {
        private var here = states
        private var ends = emptySet<Int>()
        private val waiting = mutableMapOf<Int, Set<Int>>()
        private val loose = mutableListOf<Loose>()
        private var next = watched.size

        fun step(
            pc: Int,
            op: Op,
        ) {
            close(pc)
            here = here + waiting.remove(pc).orEmpty()
            if (op.waits(player, interactions)) here = here.late()
            when (op) {
                is Op.Ask -> ask(interactions[op.interaction])
                is Op.JumpUnless -> split(pc, op)
                is Op.Jump -> leave(op.to, here)
                is Op.Lock -> if (op.endsEpisode) ends = ends + here.also { here = emptySet() }
                else -> return
            }
        }

        /** Nobody answers it any more, and what is not asked needs no bit. */
        private fun close(pc: Int) {
            val closing = loose.filter { it.def.closesAt.let { end -> end != null && end <= pc } }
            if (closing.isEmpty()) return
            val bits = closing.fold(NONE) { all, one -> all or one.bit }
            here = here.mapTo(mutableSetOf()) { it and bits.inv() }
            loose.removeAll(closing)
        }

        /** With every question that stayed open answered or not. */
        private fun Set<Int>.late(): Set<Int> = loose.fold(this) { now, open -> now + now.answering(open) }

        private fun ask(def: InteractionDef) {
            if (def.resolve != Resolution.OPTIONAL) {
                here = here.after(def)
            } else if (def.options.any { it.bits() != NONE }) {
                val open = Loose(def, if (next < BITS) ONE shl next++ else NONE)
                loose.add(open)
                here = here.mapTo(mutableSetOf()) { it or open.bit }
            }
        }

        private fun split(
            pc: Int,
            op: Op.JumpUnless,
        ) {
            val holds = here.filterTo(mutableSetOf()) { op.expr.allows(it, true) }
            here = here.filterTo(mutableSetOf()) { op.expr.allows(it, false) }
            seen(pc, Reach(holds.isNotEmpty(), here.isNotEmpty()))
            leave(op.to, here)
            here = holds
        }

        private fun leave(
            to: Int,
            states: Set<Int>,
        ) {
            waiting[to] = waiting[to].orEmpty() + states
            here = emptySet()
        }

        fun end(): Set<Int> {
            val flags = (ONE shl watched.size).dec()
            return (ends + here + waiting.values.flatten()).mapTo(mutableSetOf()) { it and flags }
        }
    }

    /** A question that stays open while the story goes on. Its [bit] stands above the flags while it is asked and unanswered. */
    private class Loose(
        val def: InteractionDef,
        val bit: Int,
    )

    /** Only who has passed the question can answer it, and only once. */
    private fun Set<Int>.answering(open: Loose): Set<Int> =
        filter { it and open.bit == open.bit }.flatMapTo(mutableSetOf()) { state ->
            open.def.options.map { (state or it.bits()) and open.bit.inv() }
        }

    private fun Set<Int>.after(def: InteractionDef): Set<Int> {
        val proof = def.present == Presentation.PROOF
        val (wrong, right) = def.options.partition { it.result == ChoiceResult.WRONG }
        val again = def.resolve == Resolution.RETRY && !proof
        val settles = if (again || (proof && def.resolve != Resolution.COMMIT)) right else def.options
        // A mistake that may be made again leaves its flags, in any number and order.
        val before = if (again) wrong.fold(this) { now, option -> now + now.with(option) } else this
        val answered = settles.flatMapTo(mutableSetOf()) { before.with(it) }
        return if (proof || settles.isEmpty()) answered + before else answered
    }

    private fun OptionDef.bits(): Int = flags.fold(NONE) { bits, flag -> bits or flag.bit() }

    private fun Set<Int>.with(option: OptionDef): Set<Int> {
        val set = option.bits()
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
        const val BITS = 31
    }
}

/**
 * The story runs on until it needs an answer, shows a page or has the player send a message. Only there is time for a question
 * that stayed open. When nobody says who the player is, it may be any message.
 */
internal fun Op.waits(
    player: ContactId?,
    interactions: List<InteractionDef>,
): Boolean =
    when (this) {
        is Op.Page -> true
        is Op.Ask -> interactions[interaction].resolve != Resolution.OPTIONAL
        is Op.Say -> (player == null || from == player) && !meta.dated && !meta.sendsItself
        else -> false
    }
