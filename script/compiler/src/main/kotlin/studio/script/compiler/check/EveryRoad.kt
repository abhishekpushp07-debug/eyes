package studio.script.compiler.check

import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.script.compiler.bind.FileDeclarations
import studio.script.compiler.bind.paper
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Phrase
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

    /**
     * [waits] when nothing at all lets the story go on there: he stands still for good. It [passes] when the story does not stop
     * for him while the table is open. It is [offered] when the paper lay before him and he let it pass. Not [sure]: nobody
     * could count the roads.
     */
    class Lack(
        val text: String,
        val waits: Boolean,
        val passes: Boolean = false,
        val offered: Boolean = false,
        val sure: Boolean = true,
    )

    /** The shortest of the roads on which nothing right can be laid, the ones on which he stands still first. */
    fun lack(hours: TableHours): Lack? {
        val question = hours.question
        val right = question.options.filter { it.result == ChoiceResult.RIGHT && it.papers().isNotEmpty() }
        if (question.options.all { it.papers().isEmpty() } || question.isCase()) return null
        val ends = question.options.filterIndexed { option, _ -> question.settles(option) }
        val table = Table(hours, (right + ends).flatMap { it.papers() })
        val roads =
            table.roads().getOrNull()
                ?: return uncounted(
                    right.ifEmpty {
                        ends
                            .takeIf {
                                hours.holds &&
                                    it.all { end -> end.papers().isNotEmpty() }
                            }.orEmpty()
                    },
                )
        val bad = roads.filter { road -> right.none { table.offers(it, road) && table.isHeard(it, road) } }
        // The list of answers opens after a few misses, so what he holds ends it, whatever has been said.
        val still = bad.filter { road -> hours.holds && ends.none { table.offers(it, road) } }
        // Where the writer marked nothing as right, nobody can miss it. He can only stand still.
        val told = still.ifEmpty { if (right.isEmpty()) emptyList() else bad }
        val road = told.minByOrNull { it.turns.size } ?: return null
        val asked = right.ifEmpty { ends }
        val text = table.text(asked, road, bad.size == roads.size)
        return Lack(text, still.isNotEmpty(), table.passes(road), table.isOffered(asked, road))
    }

    private fun uncounted(options: List<OptionDef>): Lack? {
        val papers =
            options
                .flatMap { it.papers() }
                .flatMap { paper -> paper.parts().ifEmpty { listOf(paper) } }
                .map { it.written() }
                .distinct()
        val names = papers.take(NAMED).joinToString(", ") + if (papers.size > NAMED) " or one of the others" else ""
        val text = "Not checked: more roads lead here than the studio can follow. Does he always have $names by then?"
        return Lack(text, waits = false, sure = false).takeIf { papers.isNotEmpty() }
    }

    /** Everything one question asks for, and where it comes from. */
    private inner class Table(
        private val hours: TableHours,
        asked: List<Target>,
    ) {
        private val question = hours.question
        private val place = hours.place
        private val given = asked.filterIsInstance<Target.Against>().map { it.claim.value }.distinct()
        private val said = given.associateWith(hours::said)

        /** The last stop that no road leaves out, if there is one, and those of some roads after it. */
        private val surely = hours.stops.lastOrNull { episode.pack.isAsSureAs(it, place.op) }
        private val perhaps = hours.stops.filter { surely == null || it > surely }

        /** Null for what is there from the start, and for a line that no main road of the script brings. */
        private val ways =
            asked.flatMap { it.leaves() }.distinct().associateWith { paper ->
                sources.of(paper, place)?.takeIf { it.isNotEmpty() }
            }

        /** Every road at the moment the table is cleared: where the question stands, or where one that he can leave is over. */
        fun roads(): Outcome<List<Road>> {
            val pack = episode.pack
            val last = pack.ops.lastIndex
            val open = hours.open
            val end = if (open) (question.closesAt ?: last).coerceAtMost(last) else place.op
            val door = pack.guard(end).takeIf { open }
            // Whoever does not go through the branch in which it ends is past it where the branch is.
            val branch = pack.ops.take(end).filterIsInstance<Op.JumpUnless>()
            val past = if (door == null) end else branch.last().to.coerceAtMost(last)
            val spots = listOf(end, past).map { Fact.Passed(number, it) }
            val places = (ways.values + said.values).filterNotNull().flatten()
            val stops = perhaps.map { Fact.Passed(number, it) }
            val flags = (places.map { it.guard } + pack.guard(place.op) + door).flatMap { it?.flags.orEmpty() }
            val packs = input.episodes.map { it.pack }.filter { it.header.episode <= number }
            val watched = places.map { it.fact } + stops + flags.map(Fact::Flagged) + place + spots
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

        /** Whether the sentence of one of its papers has been said there. Without a sentence there is nothing to hear. */
        fun isHeard(
            option: OptionDef,
            road: Road,
        ): Boolean =
            option.papers().any { it.isHeld(road) && (it as? Target.Against)?.claim?.value?.isSaid(road) != false }

        private fun String.isSaid(road: Road): Boolean = said[this]?.any { it.isThere(road) } != false

        /** The last moment at which he can act on this road. Null when the story never stops for him. */
        private fun last(road: Road): Int? =
            if (hours.open) perhaps.lastOrNull { Fact.Passed(number, it) in road.facts } ?: surely else place.op

        fun passes(road: Road): Boolean = last(road) == null

        private fun Source.isThere(road: Road): Boolean =
            fact in road.facts && (!hours.open || place.episode < number || place.op < (last(road) ?: NOWHERE))

        private fun Target.isHeld(road: Road): Boolean =
            when (this) {
                is SetOf -> items.count { it.isHeld(road) } >= enough
                is Target.Against, is Target.Sequence -> parts().all { it.isHeld(road) }
                else -> ways[thing()].let { from -> !passes(road) && (from == null || from.any { it.isThere(road) }) }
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

        /** Whether a paper that he lacks on this road was held out to him there. */
        fun isOffered(
            options: List<OptionDef>,
            road: Road,
        ): Boolean =
            options
                .flatMap { it.papers() }
                .flatMap { it.leaves() }
                .filterNot { it.isHeld(road) }
                .flatMap { ways[it].orEmpty() }
                .any {
                    it.lies &&
                        it.guard
                            ?.failing(road)
                            .orEmpty()
                            .isEmpty()
                }

        /** The story runs from the question to its end, and he never gets to lay anything down. */
        private fun past(road: Road): String {
            val failing =
                perhaps
                    .flatMap {
                        episode.pack
                            .guard(it)
                            ?.failing(road)
                            .orEmpty()
                    }.distinct()
            return "On IF ${FlagExpr(failing)} the story runs past \"${question.prompt}\" without waiting for him." +
                example(road)
        }

        private fun example(road: Road): String =
            words
                .example(road)
                .ifEmpty { null }
                ?.plus(".")
                .orEmpty()

        fun text(
            options: List<OptionDef>,
            road: Road,
            always: Boolean,
        ): String {
            if (passes(road)) return past(road)
            val asked = options.flatMap { it.papers() }
            val absent = asked.flatMap { it.leaves() }.distinct().filterNot { it.isHeld(road) }
            val unheard =
                asked
                    .filterIsInstance<Target.Against>()
                    .map { it.claim.value }
                    .distinct()
                    .filterNot { it.isSaid(road) }
            val from = absent.flatMap { ways[it].orEmpty() } + unheard.flatMap { said[it].orEmpty() }
            val failing = from.flatMap { it.guard?.failing(road).orEmpty() }.distinct()
            val where =
                when {
                    always -> "On every road"
                    failing.isEmpty() -> "Not on every road, but on one"
                    else -> "On IF ${FlagExpr(failing)}"
                }
            val papers = absent.map { words.reason(it, ways[it].orEmpty(), road, place) }
            val sentences = unheard.map { "\"${hours.quote(it)}\" ${words.unsaid(said[it].orEmpty(), road)}" }
            val reasons = (papers + sentences).joinToString("; ")
            val example = if (always) "" else example(road)
            return "$where he comes to \"${question.prompt}\" without anything that is right there: $reasons.$example"
        }
    }

    private companion object {
        /** Whoever reads more names than these reads none of them. */
        const val NAMED = 3
        const val NOWHERE = -1

        /** Whether whoever comes to [question] comes to [stop] as well. */
        fun EpisodePack.isAsSureAs(
            stop: Int,
            question: Int,
        ): Boolean = guard(stop)?.terms.orEmpty().all { it in guard(question)?.terms.orEmpty() }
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
                way.fact in road.facts -> "comes when the story no longer waits for him ($line)"
                way.guard?.failing(road)?.isNotEmpty() == true -> "comes only on the road ${way.guard} ($line)"
                way.place.isBehind(asked) -> "comes after this question ($line)"
                way.lies -> "is only offered, and the offer can pass ($line)"
                else -> "is not certain ($line)"
            }
        }
    return "${paper.written()} $why"
}

/** The same for a sentence that a paper is laid against. */
private fun RoadWords.unsaid(
    ways: List<Source>,
    road: Road,
): String =
    ways.joinToString(" or ") { way ->
        val line = place(way.place)
        when {
            way.fact in road.facts -> "is said when the story no longer waits for him ($line)"
            way.guard?.failing(road)?.isNotEmpty() == true -> "is said only on the road ${way.guard} ($line)"
            way.fact is Fact.Chose -> "is said only in an answer ($line)"
            else -> "is not certain ($line)"
        }
    }
