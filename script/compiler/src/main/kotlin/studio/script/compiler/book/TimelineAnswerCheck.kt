package studio.script.compiler.book

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.invalid
import studio.script.compiler.check.Fact
import studio.script.compiler.check.Road
import studio.script.compiler.check.RoadWords
import studio.script.compiler.check.Roads
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.unproven
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.story.TimelineTable

/**
 * Whether a question on the timeline can be answered: on every road that leads to it, with everything kept that the road
 * brings and every clock turned that it tells of, the silence is there and the pair disagrees. A wrong answer is one
 * that somebody can give, so for that one road and any standing of the clocks are enough.
 */
internal class TimelineAnswerCheck(
    private val input: SeasonInput,
    private val book: TimelineBook?,
) {
    private val packs = input.episodes.map { it.pack }
    private val words = RoadWords(input.episodes)

    fun check(): List<Problem> {
        // What is wrong with the book is told at its lines.
        if (book == null && TimelineTable.TABLE.name in input.source.book) return emptyList()
        return input.episodes.flatMap { episode ->
            episode.pack.ops.withIndex().flatMap { (pc, op) ->
                if (op is Op.Ask) question(episode, pc, op) else emptyList()
            }
        }
    }

    private fun question(
        episode: LoweredEpisode,
        pc: Int,
        ask: Op.Ask,
    ): List<Problem> {
        val def = episode.pack.interactions[ask.interaction]
        val answers =
            def.options
                .map { it to it.targets.mapNotNull { target -> target.asked() } }
                .filter { it.second.isNotEmpty() }
        if (def.tool != TIMELINE_TOOL || answers.isEmpty()) return emptyList()
        val number = episode.pack.header.episode
        val ref = ref(number, episode.sources.refs[pc])
        val table = book?.table(FileOrigin(input.tree.season.id, number))
        if (book == null || table == null) {
            val none = "Episode $number has no timeline: ${TimelineBook.FILE} says nothing of its things."
            return listOf(fault(ref, none))
        }
        val place = Fact.Passed(number, pc)
        val night = AskedNight(LineThings(input, book, episode, place), table, place, packs)
        val asked = answers.flatMap { it.second }
        return when (val roads = Roads.of(packs, night.watched(asked) + place, input.source.player)) {
            is Outcome.Ok -> {
                val why = NoAnswer(night, words, book, input.source.cast)
                val here = roads.value.at(place)
                answers.mapNotNull { (option, some) ->
                    val bad = here.filterNot { night.has(option, some, it) }
                    val road = bad.minByOrNull { it.turns.size }
                    val everywhere = bad.size == here.size
                    // Somebody can give this wrong answer, and more is not asked of it.
                    if (road == null || (option.result == ChoiceResult.WRONG && !everywhere)) return@mapNotNull null
                    fault(ref, why.say(option.label, some.first(), road, everywhere))
                }
            }

            is Outcome.Err -> {
                roads.unproven(ref, "Does every answer always stand on his timeline by then?")
            }
        }
    }

    private fun AskedNight.has(
        option: OptionDef,
        asked: List<Asked>,
        road: Road,
    ): Boolean = asked.any { if (option.result == ChoiceResult.WRONG) canMark(it, road) else stands(it, road) }

    private fun ref(
        episode: Int,
        line: SourceRef,
    ): SourceRef {
        val tree = input.tree.episodes.first { it.number == episode }
        return tree.bindings.overrides.choices[line]
            ?.block
            ?.ref ?: line
    }

    private fun fault(
        ref: SourceRef,
        text: String,
    ): Problem = invalid(ref, text, ProblemCode.BIND_TIMELINE_NO_ANSWER)
}
