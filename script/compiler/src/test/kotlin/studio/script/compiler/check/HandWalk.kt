package studio.script.compiler.check

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.EndingTable

/** All that is so on one single road: nothing is projected, no branch goes both ways. */
internal data class Hand(
    val flags: Set<FlagId> = emptySet(),
    val passed: Set<Pair<Int, Int>> = emptySet(),
    val pins: Set<PinId> = emptySet(),
    val open: Set<Int> = emptySet(),
    val settled: Set<EndingTable.Settled> = emptySet(),
) {
    fun facts(watched: Collection<Fact>): Set<Fact> =
        watched
            .filter { fact ->
                when (fact) {
                    is Fact.Flagged -> fact.flag in flags
                    is Fact.Passed -> fact.episode to fact.op in passed
                    is Fact.Held -> fact.pin in pins
                    is Fact.Chose -> fact.answer in settled
                }
            }.toSet()
}

/**
 * Walks every road by plain recursion, written from the rules of play and not from the walk under test. With [told] it
 * keeps to the turns of one road and shows whether that road exists.
 */
internal class HandWalk(
    private val season: List<EpisodePack>,
    private val player: ContactId,
    private val told: List<Turn>? = null,
) {
    val seen = mutableMapOf<Pair<Int, Int>, MutableSet<Hand>>()
    val ends = mutableSetOf<Hand>()

    fun run(): HandWalk = apply { step(FIRST, FIRST, Hand()) }

    private fun allowed(
        episode: Int,
        op: Int,
        option: Int?,
    ): Boolean {
        val turn = told?.firstOrNull { it.episode == episode && it.op == op } ?: return true
        val any = told.any { it.episode == episode && it.op == op && it.option == option }
        return any || (option == null && turn.option == null)
    }

    private fun step(
        index: Int,
        pc: Int,
        arriving: Hand,
    ) {
        val pack = season[index]
        val episode = pack.header.episode
        val here = arriving.copy(open = arriving.open.filter { pack.until(it) > pc }.toSet())
        if (pc == pack.ops.size) {
            val over = here.copy(open = emptySet())
            if (index == season.lastIndex) ends.add(over) else step(index.inc(), FIRST, over)
            return
        }
        if (!seen.getOrPut(episode to pc, ::mutableSetOf).add(here)) return
        val op = pack.ops[pc]
        if (pack.stops(op)) {
            for (late in here.open) {
                for (settled in pack.settled(late, here)) step(index, pc, settled)
            }
        }
        if (op is Op.JumpUnless) return step(index, if (op.expr.holds(here.flags)) pc.inc() else op.to, here)
        for (next in pack.outcomes(pc, here)) step(index, pc.inc(), next.copy(passed = next.passed + (episode to pc)))
    }

    private fun EpisodePack.stops(op: Op): Boolean =
        (op is Op.Say && op.from == player && !op.meta.dated) || op is Op.Page ||
            (op is Op.Ask && interactions[op.interaction].resolve != Resolution.OPTIONAL)

    private fun EpisodePack.until(op: Int): Int =
        when (val what = ops[op]) {
            is Op.Ask -> interactions[what.interaction].closesAt
            else -> (direction["pin.$op"]?.get("until") as? JsonPrimitive)?.intOrNull
        } ?: ops.size

    private fun EpisodePack.settled(
        late: Int,
        here: Hand,
    ): List<Hand> {
        val rest = here.copy(open = here.open - late)
        val op = ops[late]
        if (op is Op.Grant) {
            return listOf(
                rest.copy(pins = rest.pins + op.pin),
            ).filter { allowed(header.episode, late, FIRST) }
        }
        return take(late, rest) { def, option -> def.present != Presentation.PROOF || holds(def, option) }
    }

    private fun holds(
        def: InteractionDef,
        option: Int,
    ) = def.options[option].result == ChoiceResult.RIGHT

    private fun EpisodePack.take(
        pc: Int,
        here: Hand,
        may: (InteractionDef, Int) -> Boolean,
    ): List<Hand> {
        val question = (ops[pc] as Op.Ask).interaction
        val def = interactions[question]
        return def.options.indices
            .filter { may(def, it) && allowed(header.episode, pc, it) }
            .map {
                val settled = EndingTable.Settled(header.episode, question, it)
                here.copy(flags = here.flags + def.options[it].flags, settled = here.settled + settled)
            }
    }

    private fun EpisodePack.outcomes(
        pc: Int,
        here: Hand,
    ): List<Hand> =
        when (val op = ops[pc]) {
            is Op.Grant -> {
                if (op.mode == GrantMode.AUTO) {
                    listOf(here.copy(pins = here.pins + op.pin))
                } else {
                    listOf(here.copy(open = here.open + pc))
                }
            }

            is Op.Ask -> {
                asked(pc, interactions[op.interaction], here)
            }

            else -> {
                listOf(here)
            }
        }

    private fun EpisodePack.asked(
        pc: Int,
        def: InteractionDef,
        here: Hand,
    ): List<Hand> {
        val waits = here.copy(open = here.open + pc)
        val proof = def.present == Presentation.PROOF
        return when {
            def.resolve == Resolution.OPTIONAL -> listOf(waits)
            proof && def.resolve == Resolution.PATIENCE -> take(pc, here, ::holds) + waits
            proof && def.resolve == Resolution.RETRY -> take(pc, here, ::holds) + here
            def.resolve == Resolution.RETRY -> retried(pc, def, here, emptySet())
            else -> take(pc, here) { _, _ -> true }
        }
    }

    private fun EpisodePack.retried(
        pc: Int,
        def: InteractionDef,
        here: Hand,
        tried: Set<Int>,
    ): List<Hand> {
        val misses = def.options.indices.filter { def.options[it].result == ChoiceResult.WRONG && it !in tried }
        val again =
            misses.filter { allowed(header.episode, pc, it) }.flatMap {
                retried(pc, def, here.copy(flags = here.flags + def.options[it].flags), tried + it)
            }
        return again + take(pc, here) { _, option -> option !in tried && option !in misses }
    }
}

private const val FIRST = 0
