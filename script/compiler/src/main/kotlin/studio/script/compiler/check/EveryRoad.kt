package studio.script.compiler.check

import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.script.compiler.bind.FileDeclarations
import studio.script.compiler.bind.paper
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Phrase
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts

/**
 * Whether a right paper is in his hands on every road that leads to a question of the room. [PaperRoads] is content with one
 * such road, and whoever comes on the other one stands before a table on which nothing he has is right.
 */
internal class EveryRoad(
    private val input: SeasonInput,
    private val episode: LoweredEpisode,
    files: FileDeclarations?,
) {
    private val sources = PaperSources(input.tree, input.episodes, files)
    private val words = RoadWords(input.episodes)
    private val number = episode.pack.header.episode

    /** [waits] when nothing at all lets the story go on there: he stands still for good. Not [sure]: nobody could count the roads. */
    class Lack(
        val text: String,
        val waits: Boolean,
        val sure: Boolean = true,
    )

    /** The shortest of the roads on which nothing right can be laid, the ones on which he stands still first. */
    fun lack(
        question: InteractionDef,
        pc: Int,
    ): Lack? {
        val right = question.options.filter { it.result == ChoiceResult.RIGHT && it.papers().isNotEmpty() }
        if (right.isEmpty() || question.isCase()) return null
        val ends = question.options.filterIndexed { option, _ -> question.settles(option) }
        val table = Table(question, Fact.Passed(number, pc), (right + ends).flatMap { it.papers() })
        val roads = table.roads().getOrNull() ?: return Lack(right.uncounted(), waits = false, sure = false)
        val bad = roads.filter { road -> right.none { table.offers(it, road) } }
        val still =
            bad.filter { road ->
                question.resolve != Resolution.OPTIONAL && ends.none { table.offers(it, road) }
            }
        val road = still.ifEmpty { bad }.minByOrNull { it.turns.size } ?: return null
        return Lack(table.text(right.flatMap { it.papers() }, road, bad.size == roads.size), still.isNotEmpty())
    }

    private fun List<OptionDef>.uncounted(): String {
        val papers =
            flatMap { it.papers() }
                .flatMap {
                    it.parts().ifEmpty {
                        listOf(
                            it,
                        )
                    }
                }.map { it.written() }
                .distinct()
        val names = papers.take(NAMED).joinToString(", ") + if (papers.size > NAMED) " or one of the others" else ""
        return "Not checked: more roads lead here than the studio can follow. Does he always have $names by then?"
    }

    /** Everything one question asks for, and where it comes from. */
    private inner class Table(
        private val question: InteractionDef,
        private val place: Fact.Passed,
        asked: List<Target>,
    ) {
        /** Null for what is there from the start, and for a line that no main road of the script brings. */
        private val ways =
            asked.flatMap { it.leaves() }.distinct().associateWith { paper ->
                sources.of(paper, place)?.takeIf { it.isNotEmpty() }
            }

        /** Every road at the moment the table is cleared: where the question stands, or where one that he can leave is over. */
        fun roads(): Outcome<List<Road>> {
            val pack = episode.pack
            val last = pack.ops.lastIndex
            val open = question.resolve == Resolution.OPTIONAL
            val end = if (open) (question.closesAt ?: last).coerceAtMost(last) else place.op
            val door = pack.guard(end).takeIf { open }
            // Whoever does not go through the branch in which it ends is past it where the branch is.
            val branch = pack.ops.take(end).filterIsInstance<Op.JumpUnless>()
            val past = if (door == null) end else branch.last().to.coerceAtMost(last)
            val spots = listOf(end, past).map { Fact.Passed(number, it) }
            val places = ways.values.filterNotNull().flatten()
            val flags = (places.map { it.guard } + pack.guard(place.op) + door).flatMap { it?.flags.orEmpty() }
            val packs = input.episodes.map { it.pack }.filter { it.header.episode <= number }
            val watched = places.map { it.fact } + flags.map(Fact::Flagged) + place + spots
            return Roads.of(packs, watched, input.source.player).map { roads ->
                val beside = roads.at(spots.last()).filter { door?.failing(it).orEmpty().isNotEmpty() }
                val all = roads.at(spots.first()) + beside
                if (open) all.filter { place in it.facts } else all
            }
        }

        /** An answer without a paper is always there. */
        fun offers(
            option: OptionDef,
            road: Road,
        ): Boolean = option.papers().run { isEmpty() || any { it.isHeld(road) } }

        private fun Target.isHeld(road: Road): Boolean =
            when (this) {
                is SetOf -> items.count { it.isHeld(road) } >= enough
                is Target.Against, is Target.Sequence -> parts().all { it.isHeld(road) }
                else -> ways[thing()].let { from -> from == null || from.any { it.fact in road.facts } }
            }

        private fun Target.leaves(): List<Target> =
            when (this) {
                is SetOf, is Target.Against, is Target.Sequence -> parts().flatMap { it.leaves() }
                else -> listOf(thing())
            }

        /** A line of a paper is there with the paper. */
        private fun Target.thing(): Target =
            when (this) {
                is Phrase -> of.thing()
                is Target.Pin, is Target.Message -> this
                else -> paper()?.let(Target::File) ?: this
            }

        fun text(
            asked: List<Target>,
            road: Road,
            always: Boolean,
        ): String {
            val absent = asked.flatMap { it.leaves() }.distinct().filterNot { it.isHeld(road) }
            val failing = absent.flatMap { ways[it].orEmpty() }.flatMap { it.guard?.failing(road).orEmpty() }.distinct()
            val where =
                when {
                    always -> "On every road"
                    failing.isEmpty() -> "Not on every road, but on one"
                    else -> "On IF ${FlagExpr(failing)}"
                }
            val reasons = absent.joinToString("; ") { words.reason(it, ways[it].orEmpty(), road, place) }
            val example =
                if (always) {
                    ""
                } else {
                    words
                        .example(road)
                        .ifEmpty { null }
                        ?.plus(".")
                        .orEmpty()
                }
            return "$where he comes to \"${question.prompt}\" without anything that is right there: $reasons.$example"
        }
    }

    private companion object {
        /** Whoever reads more names than these reads none of them. */
        const val NAMED = 3
    }
}

/** What he has to lay for it. An answer that is only its number in the list needs nothing. */
internal fun OptionDef.papers(): List<Target> = targets.filterNot { it is Target.Pick }

/** Why this paper is not in his hands on this road when the question [asked] stands before him. */
internal fun RoadWords.reason(
    paper: Target,
    ways: List<Source>,
    road: Road,
    asked: Fact.Passed,
): String {
    if (ways.isEmpty()) return "${paper.written()} never reaches him"
    val why =
        ways.joinToString(" or ") { way ->
            val line = place(way.place)
            when {
                way.guard?.failing(road)?.isNotEmpty() == true -> "comes only on the road ${way.guard} ($line)"
                way.place.isBehind(asked) -> "comes after this question ($line)"
                way.lies -> "is only offered, and the offer can pass ($line)"
                else -> "is not certain ($line)"
            }
        }
    return "${paper.written()} $why"
}
