package studio.script.compiler.report

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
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
        direction: Map<String, JsonObject>,
        seen: (Int, Reach) -> Unit,
    ) {
        val walk = Walk(interactions, direction, seen)
        ops.forEachIndexed(walk::step)
        states = walk.end()
    }

    /** One episode from its first instruction to its last, along all roads at once. */
    private inner class Walk(
        private val interactions: List<InteractionDef>,
        private val direction: Map<String, JsonObject>,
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
                is Op.Ask -> ask(interactions[op.interaction], direction["choice.$pc"])
                is Op.JumpUnless -> split(pc, op)
                is Op.Jump -> leave(op.to, here)
                is Op.Lock -> if (op.endsEpisode) ends = ends + here.also { here = emptySet() }
                else -> return
            }
        }

        /** Nobody answers it any more, and what is not asked needs no bit. */
        private fun close(pc: Int) {
            val closing = loose.filter { it.closesAt.let { end -> end != null && end <= pc } }
            if (closing.isEmpty()) return
            val bits = closing.fold(NONE) { all, one -> all or one.bit }
            here = here.mapTo(mutableSetOf()) { it and bits.inv() }
            loose.removeAll(closing)
        }

        /** With every question that stayed open answered or not. */
        private fun Set<Int>.late(): Set<Int> = loose.fold(this) { now, open -> now + now.answering(open) }

        private fun ask(
            def: InteractionDef,
            fields: JsonObject?,
        ) {
            val ways = def.settling(fields).map { it.bits() }.distinct()
            // A mistake that may be made again leaves its flags, in any number and order.
            val before = def.mistakes().fold(here) { now, wrong -> now + now.with(wrong.bits()) }
            val asks = def.resolve != Resolution.OPTIONAL
            val answered = if (asks) ways.flatMapTo(mutableSetOf()) { before.with(it) } else emptySet()
            val left = if (asks && (ways.isEmpty() || def.passes(fields))) before else emptySet()
            here = answered + left + if (def.canWait()) here.waitingFor(def, ways) else emptySet()
        }

        /** Set aside: the story goes on and the question stays open. */
        private fun Set<Int>.waitingFor(
            def: InteractionDef,
            ways: List<Int>,
        ): Set<Int> {
            if (ways.all { it == NONE }) return this
            val open = Loose(ways, def.closesAt, if (next < BITS) ONE shl next++ else NONE)
            loose.add(open)
            return with(open.bit)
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

    /**
     * A question that stays open while the story goes on, with the flags of each answer that settles it. Its [bit] stands
     * above the flags while it is asked and unanswered.
     */
    private class Loose(
        val ways: List<Int>,
        val closesAt: Int?,
        val bit: Int,
    )

    /** Only who has passed the question can answer it, and only once. */
    private fun Set<Int>.answering(open: Loose): Set<Int> =
        filter { it and open.bit == open.bit }.flatMapTo(mutableSetOf()) { state ->
            open.ways.map { (state or it) and open.bit.inv() }
        }

    private fun OptionDef.bits(): Int = flags.fold(NONE) { bits, flag -> bits or flag.bit() }

    private fun Set<Int>.with(bits: Int): Set<Int> = if (bits == NONE) this else mapTo(mutableSetOf()) { it or bits }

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

/** The answers after which it is no longer asked, with the one that counts when its clock runs out. */
private fun InteractionDef.settling(fields: JsonObject?): List<OptionDef> {
    val late = options.getOrNull(fields.number("onTimeout") ?: return options.filter(::settles)) ?: return options
    return options.filter { settles(it) || it === late }
}

private fun InteractionDef.settles(option: OptionDef): Boolean =
    when {
        present == Presentation.PROOF -> resolve == Resolution.COMMIT || option.result == ChoiceResult.RIGHT
        resolve == Resolution.RETRY -> option.result != ChoiceResult.WRONG
        else -> true
    }

private fun InteractionDef.mistakes(): List<OptionDef> =
    if (resolve == Resolution.RETRY && present != Presentation.PROOF) options.filterNot(::settles) else emptyList()

/** Nobody has to answer: the patience for a proof has an end, and a clock may run out with nothing said. */
private fun InteractionDef.passes(fields: JsonObject?): Boolean =
    (present == Presentation.PROOF && resolve != Resolution.COMMIT) ||
        ((fields.number("deadline") ?: NEVER) > NEVER && fields.number("onTimeout") == null)

private const val NEVER = 0

/** The player may put it aside and answer later. */
private fun InteractionDef.canWait(): Boolean =
    resolve == Resolution.OPTIONAL || (present == Presentation.PROOF && resolve == Resolution.PATIENCE)

private fun JsonObject?.number(key: String): Int? = (this?.get(key) as? JsonPrimitive)?.intOrNull
