package studio.sim

import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Anchor
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.ir.parts

/**
 * What the way to a goal can still depend on, read once from the pack. Control only runs forward and a flag is never
 * taken back, so each fact is kept with the last instruction that asks for it and forgotten after that.
 */
internal class RoadAhead(
    val pack: EpisodePack,
    private val player: ContactId,
    private val goals: Set<Int>,
) {
    private val ops = pack.ops
    private val guards = guards()
    private val questions = ops.indices.mapNotNull(::question)

    private val evidence: Map<PinId, Int> = lasting { it.evidence() }

    private val texts: Map<String, Int> = lasting { it.messages() }

    /** Conditional messages that an answer points at. Every other line of the script was heard on every road. */
    val heard: Map<Int, Int> =
        ops.indices
            .filter { guards[it].isNotEmpty() }
            .mapNotNull { pc -> last(listOf(ops[pc]))?.let { pc to it } }
            .toMap()

    /** Answers that bring such a message themselves. */
    val said: Map<OptionKey, Int> =
        pack.interactions
            .flatMapIndexed { question, def ->
                def.options.mapIndexedNotNull { index, option ->
                    last(option.outcome)?.let { OptionKey(question, index) to it }
                }
            }.toMap()

    /** Where a later proof looks for the contact it is meant for. It is bound when the question is asked. */
    val anchors: Map<Anchor, Int> =
        questions
            .filter { it.def.losesPatience() }
            .flatMap { question -> looks(question).map { it to question.pc } }
            .toMap()

    /** The last question that closes unasked when the contact has had enough. */
    val tested: Int = questions.filter { it.def.losesPatience() }.maxOfOrNull { it.until } ?: NOWHERE

    /** Flags that decide how long the way is, and the few of them that decide whether there is one. */
    val flags: Map<FlagId, Int> = reads { it in goals || carries(it) || asks(ops[it]) }
    val needed: Map<FlagId, Int> = needed()

    private val left = distances()

    /** The last question a pin makes a difference to. Where patience can run out, showing any other pin costs some too. */
    fun shown(pin: PinId): Int = maxOf(evidence[pin] ?: NOWHERE, tested)

    /** Fewest inputs from here to a goal, as if the player could choose the side of every condition. */
    fun inputs(pc: Int): Int = left[pc]

    /** False when a condition around the goal needs a flag that is set for good, or that nothing ahead can set. */
    fun possible(
        pc: Int,
        flags: Set<FlagId>,
    ): Boolean = goals.any { possible(it, pc, flags) }

    private fun possible(
        goal: Int,
        pc: Int,
        flags: Set<FlagId>,
    ): Boolean =
        guards[goal].filter { it >= pc }.all { guard ->
            (ops[guard] as Op.JumpUnless).expr.terms.all { term ->
                if (term.negated || term.flag in flags) {
                    term.negated != (term.flag in flags)
                } else {
                    questions.any {
                        it.pc < guard && it.until >= pc &&
                            it.sets(
                                term.flag,
                            ) && possible(it.pc, pc, flags)
                    }
                }
            }
        }

    private fun guards(): List<List<Int>> {
        val around = List(ops.size) { mutableListOf<Int>() }
        for ((pc, op) in ops.withIndex()) {
            if (op is Op.JumpUnless) (pc.inc() until op.to).forEach { around[it].add(pc) }
        }
        return around
    }

    /** An optional question can outlive its instruction. */
    private fun question(pc: Int): Question? {
        val def = pack.interactions[(ops[pc] as? Op.Ask ?: return null).interaction]
        val until = if (def.resolve == Resolution.OPTIONAL) def.closesAt ?: ops.lastIndex else pc
        return Question(pc, until, def)
    }

    private fun <T> lasting(facts: (InteractionDef) -> List<T>): Map<T, Int> =
        questions
            .flatMap { question ->
                facts(question.def).map { it to question.until }
            }.sortedBy { it.second }
            .toMap()

    /** The last question that points at one of these messages. A message without words of its own may be any of them. */
    private fun last(ops: List<Op>): Int? =
        ops
            .filterIsInstance<Op.Say>()
            .flatMap { say ->
                val words = (say.body as? Body.Text)?.let { Fold.normalize(it.text) }
                texts.filterKeys { words == null || it in words }.values
            }.maxOrNull()

    private fun looks(question: Question): List<Anchor> {
        val anchor = question.def.anchor ?: return threads(question.pc).map(Anchor::LastFromContact)
        return listOf(anchor)
    }

    /** The threads the story can stand in at an instruction, back to one that it enters on every road there. */
    private fun threads(pc: Int): List<ThreadId> {
        val entered = ops.indices.filter { it < pc && ops[it] is Op.Enter }
        val sure = entered.indexOfLast { guards[pc].containsAll(guards[it]) }.coerceAtLeast(NONE)
        return entered.drop(sure).mapNotNull { ((ops[it] as Op.Enter).context as? OpContext.InThread)?.id }.distinct()
    }

    private fun reads(matters: (Int) -> Boolean): Map<FlagId, Int> =
        buildMap {
            for ((pc, op) in ops.withIndex()) {
                if (op !is Op.JumpUnless || goals.none { it > pc }) continue
                if ((pc.inc() until op.to).any(matters)) op.expr.flags.forEach { put(it, pc) }
            }
        }

    private fun needed(): Map<FlagId, Int> {
        var known = emptyMap<FlagId, Int>()
        while (true) {
            val setters =
                questions
                    .filter { question ->
                        known.keys.any(question::sets)
                    }.mapTo(mutableSetOf()) { it.pc }
            val next = reads { it in goals || it in setters || carries(it) }
            if (next == known) return known
            known = next
        }
    }

    private fun carries(pc: Int): Boolean = pc in heard || (ops[pc] as? Op.Grant)?.let { shown(it.pin) >= pc } == true

    private fun asks(op: Op): Boolean =
        op is Op.Ask || op is Op.Page || (op is Op.Say && op.from == player && !op.meta.dated)

    private fun waits(op: Op): Boolean =
        asks(op) && (op !is Op.Ask || pack.interactions[op.interaction].resolve != Resolution.OPTIONAL)

    private fun costs(op: Op): Boolean =
        waits(op) && (op !is Op.Ask || !pack.interactions[op.interaction].losesPatience())

    private fun distances(): List<Int> {
        val left = MutableList(ops.size.inc()) { NEVER }
        for (pc in ops.indices.reversed()) {
            val op = ops[pc]
            left[pc] =
                when {
                    pc in goals -> NONE
                    op is Op.Jump -> left[op.to]
                    op is Op.JumpUnless -> eitherWay(pc, op, left) ?: minOf(left[pc.inc()], left[op.to])
                    left[pc.inc()] == NEVER -> NEVER
                    else -> left[pc.inc()] + if (costs(op)) ONE else NONE
                }
        }
        return left
    }

    /** `IF A`, then `IF -A`: one of the two always plays, so the way is at least as long as the shorter one. */
    private fun eitherWay(
        pc: Int,
        first: Op.JumpUnless,
        left: List<Int>,
    ): Int? {
        val next = (first.to until ops.size).firstOrNull { ops[it] is Op.JumpUnless || waits(ops[it]) } ?: return null
        val second = ops[next] as? Op.JumpUnless ?: return null
        val term = first.expr.terms.singleOrNull() ?: return null
        val opposite = second.expr.terms.singleOrNull() == term.copy(negated = !term.negated)
        if (!opposite || left[second.to] == NEVER || goals.any { it in pc until second.to }) return null
        return left[second.to] + minOf(left[pc.inc()] - left[first.to], left[next.inc()] - left[second.to])
    }

    private class Question(
        val pc: Int,
        val until: Int,
        val def: InteractionDef,
    ) {
        fun sets(flag: FlagId): Boolean = def.options.any { flag in it.flags }
    }

    companion object {
        const val NEVER = Int.MAX_VALUE
        private const val NOWHERE = -1
        private const val NONE = 0
        private const val ONE = 1
    }
}

private fun InteractionDef.evidence(): List<PinId> =
    options.flatMap { it.pins } + leaves().filterIsInstance<Target.Pin>().map { it.id }

internal fun InteractionDef.losesPatience(): Boolean = present == Presentation.PROOF && resolve != Resolution.COMMIT

private fun InteractionDef.messages(): List<String> =
    leaves().filterIsInstance<Target.Message>().map { Fold.normalize(it.fragment) }

private fun InteractionDef.leaves(): List<Target> = options.flatMap { it.targets }.flatMap { it.leaves() }

private fun Target.leaves(): List<Target> = parts().flatMap { it.leaves() }.ifEmpty { listOf(this) }
