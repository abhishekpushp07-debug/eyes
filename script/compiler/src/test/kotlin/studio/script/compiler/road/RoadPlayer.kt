package studio.script.compiler.road

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

/** Tries everything a player can do, one road after the other, and knows nothing of what matters. */
internal class Player(
    private val packs: List<EpisodePack>,
    private val goal: Goal,
) {
    private val done = mutableListOf<Played>()

    class Played(
        val picks: List<Pick>,
        val reaches: Boolean,
    ) {
        fun follows(named: List<Pick>): Boolean =
            named.groupBy { it.episode to it.interaction }.all { (question, wanted) ->
                picks.filter { it.episode to it.interaction == question } == wanted
            }
    }

    private data class Place(
        val pack: EpisodePack,
        val pc: Int,
        val facts: Set<Fact> = emptySet(),
        val open: Set<Int> = emptySet(),
        val picks: List<Pick> = emptyList(),
    )

    fun roads(): List<Played> {
        stand(Place(packs.first(), START))
        return done
    }

    private fun end(
        place: Place,
        reaches: Boolean,
    ) {
        done += Played(place.picks, reaches && goal.test(place.facts intersect goal.facts))
    }

    private fun stand(place: Place) {
        val (pack, pc) = place
        val number = pack.header.episode
        if (pc >= pack.ops.size) {
            val next = packs.firstOrNull { it.header.episode == number.inc() }
            return if (next ==
                null
            ) {
                end(place, goal.op == null)
            } else {
                stand(place.copy(pack = next, pc = START, open = emptySet()))
            }
        }
        val open =
            place.open.filterTo(mutableSetOf()) { index ->
                pack.interactions[index].closesAt.let {
                    it == null ||
                        it > pc
                }
            }
        val here = place.copy(open = open)
        for (index in open) {
            for (taken in pack.interactions[index].takings()) {
                stand(
                    here.answered(index, taken).copy(
                        open =
                            open - index,
                    ),
                )
            }
        }
        if (goal.op == pc && goal.episode == number) return end(here, true)
        act(here.copy(facts = here.facts + Fact.Passed(number, pc)))
    }

    private fun act(place: Place) {
        val pc = place.pc
        when (val op = place.pack.ops[pc]) {
            is Op.Jump -> {
                stand(place.copy(pc = op.to))
            }

            is Op.JumpUnless -> {
                val flags = place.facts.filterIsInstance<Fact.Holds>().mapTo(mutableSetOf()) { it.flag }
                stand(place.copy(pc = if (op.expr.holds(flags)) pc.inc() else op.to))
            }

            is Op.Lock -> {
                stand(place.copy(pc = place.pack.ops.size))
            }

            is Op.Ask -> {
                ask(place, op.interaction)
            }

            else -> {
                stand(place.copy(pc = pc.inc()))
            }
        }
    }

    private fun ask(
        place: Place,
        index: Int,
    ) {
        val def = place.pack.interactions[index]
        val after = place.pc.inc()
        for (taken in def.takings()) stand(place.answered(index, taken).copy(pc = after))
        val aside = place.answered(index, emptyList()).copy(pc = after)
        if (def.resolve == Resolution.OPTIONAL || def.present == Presentation.PROOF) {
            stand(aside.copy(open = place.open + index))
        } else if ("choice.${place.pc}" in place.pack.direction) {
            stand(aside)
        }
    }

    private fun Place.answered(
        index: Int,
        taken: List<Int>,
    ): Place {
        val told = taken.flatMap { pack.interactions[index].options[it].flags }.map { Fact.Holds(it) }
        return copy(facts = facts + told, picks = picks + Pick(pack.header.episode, pc, index, taken))
    }

    /** Misses can be tried in any number before a retry is over. A proof counts only once it is right. */
    private fun InteractionDef.takings(): List<List<Int>> {
        val wrong = options.indices.filter { options[it].result == ChoiceResult.WRONG }
        val good = options.indices - wrong.toSet()
        return when {
            present == Presentation.PROOF -> good.map { listOf(it) }
            resolve == Resolution.RETRY -> wrong.subsets().flatMap { first -> good.map { first + it } }
            else -> options.indices.map { listOf(it) }
        }
    }

    private fun List<Int>.subsets() = fold(listOf(emptyList<Int>())) { all, one -> all + all.map { it + one } }
}

/** `ask A | -`, also `optional`, `retry`, `proof` and `timed`; `!A` is a miss, `~5` closes it; `if A-B > 4`, `go 7`, `end`, `-`. */
internal fun pack(
    episode: Int,
    script: String,
): EpisodePack {
    val lines = script.split(", ")
    var asked = START
    val ops = lines.map { line -> if (line.substringBefore(' ') in KINDS) Op.Ask(asked++) else step(line.split(' ')) }
    val limit = JsonObject(mapOf("deadline" to JsonPrimitive(LIMIT)))
    return EpisodePack(
        PackHeader(
            TitleId("sample"),
            SeasonId("s"),
            episode,
            "",
            checkNotNull(StoryDate.parse("1 Jan 2030").getOrNull()),
            "",
        ),
        ops,
        lines.filter { it.substringBefore(' ') in KINDS }.map(::question),
        direction = timed.associate { "choice.$it" to limit },
    )
}

private fun step(words: List<String>): Op =
    when (words.first()) {
        "if" -> {
            Op.JumpUnless(
                checkNotNull(FlagExpr.parse(words[words.indices.first.inc()]).getOrNull()),
                words.last().toInt(),
            )
        }

        "go" -> {
            Op.Jump(words.last().toInt())
        }

        "end" -> {
            Op.Lock("End", true)
        }

        else -> {
            Op.Narrate(listOf("-"))
        }
    }

private fun question(line: String): InteractionDef {
    val (kind, rest) = line.split(' ', limit = PARTS)
    val options =
        rest.substringBefore(" ~").split(" | ").map { option ->
            val flags =
                option
                    .removePrefix("!")
                    .takeIf { it != "-" }
                    ?.split('+')
                    .orEmpty()
                    .map(::FlagId)
            OptionDef(
                option,
                result = if (option.startsWith('!')) ChoiceResult.WRONG else ChoiceResult.RIGHT,
                flags = flags,
            )
        }
    val present = if (kind == "proof") Presentation.PROOF else Presentation.CARD
    return InteractionDef(
        present,
        null,
        KINDS.getValue(kind),
        "?",
        null,
        options,
        rest.substringAfter(" ~", "").toIntOrNull(),
    )
}

private val DATE = checkNotNull(StoryDate.parse("1 Jan 2030").getOrNull())
private const val START = 0
private const val LIMIT = 60
private const val PARTS = 2
private val KINDS =
    mapOf(
        "ask" to Resolution.COMMIT,
        "timed" to Resolution.COMMIT,
        "optional" to Resolution.OPTIONAL,
        "retry" to Resolution.RETRY,
        "proof" to Resolution.PATIENCE,
    )
