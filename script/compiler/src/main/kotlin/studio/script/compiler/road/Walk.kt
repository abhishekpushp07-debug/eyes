package studio.script.compiler.road

import studio.kernel.FlagId
import studio.script.model.ir.Op
import java.math.BigInteger

/** Each state with the first answers that led to it. A state has one bit for each thing that has happened. */
internal typealias States = MutableMap<BigInteger, Step?>

internal class Step(
    val pick: Pick,
    val before: Step?,
)

internal fun Step?.picks(): List<Pick> = generateSequence(this) { it.before }.map { it.pick }.toList().reversed()

/** Which bit stands for what. The numbering belongs to one search and never leaves it. */
internal class Bits {
    private val known = mutableMapOf<Fact, BigInteger>()
    private var next = BigInteger.ONE

    fun fresh(): BigInteger = next.also { next = it + it }

    fun of(fact: Fact): BigInteger = known.getOrPut(fact) { fresh() }

    fun of(flags: Iterable<FlagId>): BigInteger =
        flags.fold(BigInteger.ZERO) { sum, flag -> sum or of(Fact.Holds(flag)) }
}

/** One episode, from every state in which somebody may begin it. Roads that meet in one state go on as one. */
internal class Walk(
    private val map: EpisodeMap,
    private val goal: Goal,
    private val matters: Matters,
    private val bits: Bits,
) {
    private val arrivals = arrayOfNulls<States>(map.end.inc())
    private val target = goal.op?.takeIf { goal.episode == map.number }

    /** Questions that were set aside and can still be answered, each with its bit. */
    private val open = linkedMapOf<Question, BigInteger>()
    var laid: Int = NONE
        private set

    /** The states at the end, or on arrival at the goal. Null when there are more than [limit]. */
    fun from(
        start: States,
        limit: Int,
    ): States? {
        arrive(map.pack.ops.indices.first, start)
        for (pc in map.pack.ops.indices) {
            val states = later(pc, arrivals[pc] ?: continue)
            if (pc == target) return states
            laid += states.size
            if (laid > limit) return null
            step(pc, passed(pc, states))
            arrivals[pc] = null
        }
        val ended = arrivals[map.end].takeIf { target == null }
        return ended?.without(open.values) ?: linkedMapOf()
    }

    /** What arrives first is taken over as it is, so a stretch where nothing matters costs nothing. */
    private fun arrive(
        at: Int,
        states: States,
    ) {
        val here = arrivals[at]
        if (here == null) arrivals[at] = states else for ((state, step) in states) here.putIfAbsent(state, step)
    }

    private fun step(
        pc: Int,
        states: States,
    ) {
        val op = map.pack.ops[pc]
        val question = map.question(pc)
        when {
            question != null && question.def.options.any { option -> option.flags.any(matters.flags::contains) } -> {
                arrive(pc.inc(), ask(pc, question, states))
            }

            op is Op.JumpUnless && matters.decides(map, pc) -> {
                val all = bits.of(op.expr.flags)
                val wanted =
                    bits.of(
                        op.expr.terms
                            .filterNot { it.negated }
                            .map { it.flag },
                    )
                val (on, aside) = states.entries.partition { (state, _) -> state and all == wanted }
                arrive(pc.inc(), on.associateTo(linkedMapOf()) { it.toPair() })
                arrive(map.next(pc).last(), aside.associateTo(linkedMapOf()) { it.toPair() })
            }

            else -> {
                arrive(if (op is Op.JumpUnless) map.meeting(pc) else map.next(pc).last(), states)
            }
        }
    }

    private fun passed(
        pc: Int,
        states: States,
    ): States {
        val fact = Fact.Passed(map.number, pc)
        return if (fact in goal.facts) states.mapKeysTo(linkedMapOf()) { it.key or bits.of(fact) } else states
    }

    private fun ask(
        pc: Int,
        question: Question,
        states: States,
    ): States {
        val after: States = linkedMapOf()
        answer(pc, question, states, after)
        if (!question.lingers && !question.lapses) return after
        val waits = if (question.lingers) bits.fresh().also { open[question] = it } else BigInteger.ZERO
        val aside = Pick(map.number, pc, question.index, emptyList())
        for ((state, step) in states) after.putIfAbsent(state or waits, Step(aside, step))
        return after
    }

    private fun answer(
        pc: Int,
        question: Question,
        states: Map<BigInteger, Step?>,
        after: States,
    ) {
        for (taken in question.answers(matters.flags)) {
            val told = bits.of(question.effect(taken) intersect matters.flags)
            val pick = Pick(map.number, pc, question.index, taken)
            for ((state, step) in states) after.putIfAbsent(state or told, Step(pick, step))
        }
    }

    /** What was set aside is answered here, or its time is over. */
    private fun later(
        pc: Int,
        states: States,
    ): States {
        val over = open.filterKeys { question -> question.def.closesAt.let { it != null && it <= pc } }
        open -= over.keys
        val here = if (over.isEmpty()) states else states.without(over.values)
        for ((question, bit) in open) {
            val waiting = here.filterKeys { it and bit == bit }.mapKeys { it.key - bit }
            answer(pc, question, waiting, here)
        }
        return here
    }

    private fun States.without(gone: Collection<BigInteger>): States {
        val after: States = linkedMapOf()
        val mask = gone.fold(BigInteger.ZERO, BigInteger::or)
        for ((state, step) in this) after.putIfAbsent(state.andNot(mask), step)
        return after
    }
}

private const val NONE = 0
