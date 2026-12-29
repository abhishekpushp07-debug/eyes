package studio.script.compiler.paper

import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bind.invalid
import studio.script.compiler.check.Fact
import studio.script.compiler.check.PaperSources
import studio.script.compiler.check.Road
import studio.script.compiler.check.RoadWords
import studio.script.compiler.check.Roads
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.Source
import studio.script.compiler.check.guard
import studio.script.compiler.check.openUntil
import studio.script.compiler.check.written
import studio.script.model.ir.Target

/** Whether the papers of a question are there on every road that leads to it. Its table opens only when they are. */
internal class PaperRoads(
    season: SeasonInput,
    private val player: ContactId,
) {
    private val packs = season.episodes.map { it.pack }.associateBy { it.header.episode }
    private val words = RoadWords(season.episodes)
    private val sources =
        PaperSources(season.tree, season.episodes, season.source.fileDeclarations().getOrNull())

    /** Each of [needs] is one paper he needs, with every paper that would do. */
    fun problems(
        ref: SourceRef,
        place: Fact.Passed,
        needs: List<Set<Target.File>>,
    ): List<Problem> {
        val open = needs.mapNotNull { papers -> ways(papers, place)?.let { papers to it } }.toMap()
        if (open.isEmpty()) return emptyList()
        val all = open.values.flatten()
        val guards = all.map { it.guard } + packs.getValue(place.episode).guard(place.op)
        val flags = guards.flatMap { it?.flags.orEmpty() }
        val watched = all.map { it.fact } + flags.map(Fact::Flagged) + place
        return when (val roads = Roads.of(packs.values.toList(), watched, player)) {
            is Outcome.Err -> {
                roads.problems.map { it.copy(severity = Severity.WARNING, ref = ref) }
            }

            is Outcome.Ok -> {
                open.mapNotNull { (papers, ways) ->
                    roads.value
                        .at(place)
                        .without(papers, ways)
                        ?.let { told(it, ref) }
                }
            }
        }
    }

    /** Null when one of the [papers] is there for sure, and so for a question that waits until one has come. */
    private fun ways(
        papers: Set<Target.File>,
        place: Fact.Passed,
    ): List<Source>? {
        val end = packs.getValue(place.episode).openUntil(place.op) ?: place.op
        val ways = papers.map { sources.of(it, place) ?: return null }.flatten()
        return ways.takeIf { all ->
            all.none { it.guard == null && !it.lies && it.place.episode == place.episode && it.place.op < end }
        }
    }

    private fun List<Road>.without(
        papers: Set<Target.File>,
        ways: List<Source>,
    ): String? {
        val road = filter { road -> ways.none { it.fact in road.facts } }.minByOrNull { it.turns.size } ?: return null
        val named = papers.joinToString(" or ") { it.written() }.ifEmpty { "a right answer" }
        val comes = ways.joinToString(" or ") { words.place(it.place) }.ifEmpty { "nowhere" }
        return "This is asked before he has $named, and nothing else helps him. It comes at $comes.${words.example(
            road,
        )}"
    }

    private fun told(
        text: String,
        ref: SourceRef,
    ): Problem = invalid(ref, text, ProblemCode.STORY_PAPER_NO_GROUND)
}
