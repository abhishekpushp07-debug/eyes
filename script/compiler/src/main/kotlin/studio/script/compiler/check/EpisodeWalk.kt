package studio.script.compiler.check

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.EndingTable
import studio.script.model.story.fieldSilence

/** How somebody got here, newest turn first. States share the part they have in common. */
internal class Trail(
    val before: Trail?,
    val turn: Turn,
) {
    val length: Int = before.size().inc()
}

private fun Trail?.size(): Int = this?.length ?: FIRST

internal fun Trail?.turns(): List<Turn> = generateSequence(this) { it.before }.map { it.turn }.toList().reversed()

/** The states that meet at one moment. Each is one bit for every fact, and keeps its shortest trail. */
internal class States {
    val trails = linkedMapOf<Long, Trail?>()

    fun add(
        state: Long,
        trail: Trail?,
    ) {
        val known = trails[state]
        if (state !in trails || trail.size() < known.size()) trails[state] = trail
    }
}

private data class End(
    val option: Int?,
    val gain: Long,
)

/** What a question can bring: any number of [misses], after which he is asked again, then one of [ends]. */
private class Answers(
    val misses: List<End>,
    ends: List<End>,
    unanswered: List<End> = emptyList(),
) {
    /** Options that bring the same are one. */
    val ends = ends.distinctBy { it.gain }

    /** While it stands in front of him it can also end by itself. What he has set aside has no clock any more. */
    val now = (ends + unanswered).distinctBy { it.gain }
}

/** An optional question, a proof he put aside or a pin he may pick up. It waits until operation [until] and is gone. */
private class Open(
    val op: Int,
    val until: Int,
    val bit: Long,
    val answers: Answers,
)

/** One episode, operation by operation, after the rules of the engine. Operations only ever lead forward. */
internal class EpisodeWalk(
    private val pack: EpisodePack,
    private val bits: Map<Fact, Long>,
    private val player: ContactId,
    private val limit: Int,
) {
    private val ops = pack.ops
    private val episode = pack.header.episode
    private val waiting = arrayOfNulls<States>(ops.size.inc())
    private val answers = ops.indices.associateWith(::answers)
    private val open = opens()

    val arrivals: List<States?> get() = waiting.asList()

    /** The states after the last lock, or null when there are more than [limit] at one moment. */
    fun run(entering: States): States? {
        if (bits.size + open.size > Long.SIZE_BITS) return null
        waiting[ops.indices.first] = entering
        for ((pc, op) in ops.withIndex()) {
            val here = settle(pc, waiting[pc] ?: continue)
            if (here.trails.size > limit) return null
            waiting[pc] = here
            when (op) {
                is Op.Jump -> pass(op.to, here)
                is Op.JumpUnless -> branch(op, pc, here)
                else -> pass(pc.inc(), after(pc, here))
            }
        }
        return waiting.last()?.let { close(it) { true } }
    }

    private fun pass(
        to: Int,
        states: States,
    ) {
        val known = waiting[to]
        if (known == null) {
            waiting[to] = states
        } else {
            val all = States()
            for (some in listOf(known, states)) some.trails.forEach { (state, trail) -> all.add(state, trail) }
            waiting[to] = all
        }
    }

    private fun branch(
        op: Op.JumpUnless,
        pc: Int,
        here: States,
    ) {
        val inside = States()
        val past = States()
        for ((state, trail) in here.trails) (if (op.expr.canHold(state)) inside else past).add(state, trail)
        if (inside.trails.isNotEmpty()) pass(pc.inc(), inside)
        if (past.trails.isNotEmpty()) pass(op.to, past)
    }

    /** True unless a flag that is watched speaks against it. Behind the flags that are not watched nothing comes true. */
    private fun FlagExpr.canHold(state: Long): Boolean =
        terms.all { term ->
            val bit = bits[Fact.Flagged(term.flag)]
            bit == null || (state and bit != NOTHING) != term.negated
        }

    /** Before an operation runs, what has expired is closed. Where the game waits for him, he may settle the rest. */
    private fun settle(
        pc: Int,
        arriving: States,
    ): States {
        val here = close(arriving) { pc >= it.until }
        if (!pack.waits(pc, player)) return here
        return open.fold(here) { states, one -> settled(states, one, one.answers.ends) }
    }

    private fun settled(
        states: States,
        open: Open,
        ends: List<End>,
    ): States {
        val result = States()
        for ((state, trail) in states.trails) {
            result.add(state, trail)
            if (state and open.bit == NOTHING) continue
            for (end in ends) {
                result.add((state and open.bit.inv()) or end.gain, Trail(trail, Turn(episode, open.op, end.option)))
            }
        }
        return result
    }

    private inline fun close(
        states: States,
        expired: (Open) -> Boolean,
    ): States {
        val gone = open.filter(expired)
        if (gone.isEmpty()) return states
        val result = States()
        for ((state, trail) in states.trails) {
            val left = gone.filter { state and it.bit != NOTHING }
            val end = left.fold(trail) { way, one -> Trail(way, Turn(episode, one.op, null)) }
            result.add(left.fold(state) { rest, one -> rest and one.bit.inv() }, end)
        }
        return result
    }

    private fun after(
        pc: Int,
        here: States,
    ): States {
        val passed = bits[Fact.Passed(episode, pc)] ?: NOTHING
        val grant = ops[pc] as? Op.Grant
        val pin = grant?.takeIf { it.mode == GrantMode.AUTO }?.let { bits[Fact.Held(it.pin)] } ?: NOTHING
        val pending = open.singleOrNull { it.op == pc }
        val gained = here.gaining(passed or pin or (pending?.bit ?: NOTHING))
        return when {
            pending == null -> answered(pc, gained)
            pack.waits(pc, player) -> settled(gained, pending, pending.answers.now)
            else -> gained
        }
    }

    private fun States.gaining(gain: Long): States {
        if (gain == NOTHING) return this
        return States().also { all -> trails.forEach { (state, trail) -> all.add(state or gain, trail) } }
    }

    private fun answered(
        pc: Int,
        here: States,
    ): States {
        val answers = answers.getValue(pc) ?: return here
        var states = here
        for (miss in answers.misses) {
            val more = States()
            for ((state, trail) in states.trails) {
                more.add(state, trail)
                more.add(state or miss.gain, Trail(trail, Turn(episode, pc, miss.option)))
            }
            states = more
        }
        val decides = answers.misses.isNotEmpty() || answers.now.size > ONE
        val result = States()
        for ((state, trail) in states.trails) {
            for (end in answers.now) {
                val way = if (decides) Trail(trail, Turn(episode, pc, end.option)) else trail
                result.add(state or end.gain, way)
            }
        }
        return result
    }

    private fun opens(): List<Open> {
        val top = bits.size
        val late = ops.indices.filter { answers[it] != null && pack.openUntil(it) != null }
        return late.mapIndexed { index, pc ->
            Open(pc, checkNotNull(pack.openUntil(pc)), LOWEST shl (top + index), checkNotNull(answers[pc]))
        }
    }

    /** Null when no answer makes a difference to what is watched. */
    private fun answers(pc: Int): Answers? {
        val op = ops[pc]
        val answers =
            when (op) {
                is Op.Ask -> answers(pc, op.interaction)
                is Op.Grant -> bits[Fact.Held(op.pin)]?.takeIf { op.mode == GrantMode.MANUAL }?.let(::picked)
                else -> null
            }
        return answers?.takeIf { all -> (all.misses + all.now).any { it.gain != NOTHING } }
    }

    private fun picked(pin: Long) = Answers(emptyList(), listOf(End(FIRST, pin)))

    private fun answers(
        pc: Int,
        question: Int,
    ): Answers {
        val def = pack.interactions[question]
        val patient = def.present == Presentation.PROOF && def.resolve != Resolution.COMMIT
        val again = !patient && def.resolve == Resolution.RETRY
        val (settling, others) =
            def.options.indices.partition { option ->
                val result = def.options[option].result
                if (patient) result == ChoiceResult.RIGHT else !again || result != ChoiceResult.WRONG
            }
        val misses = if (again) others.map { End(it, def.options[it].gain()) } else emptyList()
        val fields = pack.direction["choice.$pc"]
        val late = late(question, fields)
        val runsOut = late == null && fields.hasClock()
        val none = listOf(End(null, NOTHING)).takeIf { (patient || runsOut) && pack.openUntil(pc) == null }.orEmpty()
        val unanswered = listOfNotNull(late).map { end(question, it) } + none
        return Answers(misses.filter { it.gain != NOTHING }, settling.map { end(question, it) }, unanswered)
    }

    private fun end(
        question: Int,
        option: Int,
    ): End {
        val chosen = bits[Fact.Chose(EndingTable.Settled(episode, question, option))] ?: NOTHING
        return End(option, pack.interactions[question].options[option].gain() or chosen)
    }

    /**
     * What the engine takes when the time is up. It asks no more then, be it a miss. An examined phone is taken away
     * without a deadline, and in a field silence is an order too.
     */
    private fun late(
        question: Int,
        fields: JsonObject?,
    ): Int? = fields.number("onTimeout") ?: pack.fieldSilence(question).takeIf { fields.hasClock() }

    /** The engine knows no clock without a second on it. */
    private fun JsonObject?.hasClock(): Boolean = (number("deadline") ?: NO_TIME) > NO_TIME

    private fun OptionDef.gain(): Long =
        flags.fold(NOTHING) { sum, flag -> sum or (bits[Fact.Flagged(flag)] ?: NOTHING) }
}

private const val FIRST = 0
private const val ONE = 1
private const val NO_TIME = 0
