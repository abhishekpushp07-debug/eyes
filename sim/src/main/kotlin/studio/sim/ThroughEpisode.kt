package studio.sim

import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op

/**
 * Why a season played by the robot is not finished yet: somebody got stuck, a passage nobody entered, an option nobody
 * could give. A sentence names a place in the script and never a word of the story.
 *
 * [closed] are places the writer shut on purpose, as `e4:120`. One that is entered after all is named too.
 */
internal fun PlaytestResult.unfinished(
    played: List<LoweredEpisode>,
    closed: Set<String> = emptySet(),
): List<String> =
    played.flatMapIndexed { index, episode ->
        val name = "e${episode.pack.header.episode}"
        val never = content[index].run { dead + rare }.flatMap { it.lines }.toSortedSet()
        val shut =
            closed
                .filter {
                    it.startsWith("$name:")
                }.mapNotNullTo(mutableSetOf()) { it.substringAfter(':').toIntOrNull() }
        val stuck =
            report.stops[index]
                .filterKeys { it != Stop.ENDED }
                .values
                .sum()
        listOfNotNull(
            "$name: $stuck of ${report.stops[index].values.sum()} seasons got stuck".takeIf { stuck > NONE },
        ) +
            (never - shut).map { "$name:$it is never entered" } +
            (shut - never).map { "$name:$it is said to be closed, and somebody came there" } +
            ungiven(index, episode)
    }

/** Only questions that were asked: behind a passage nobody entered every option is missing for that one reason. */
private fun PlaytestResult.ungiven(
    index: Int,
    episode: LoweredEpisode,
): List<String> =
    episode.pack.ops.withIndex().flatMap { (pc, op) ->
        val question = (op as? Op.Ask)?.interaction?.takeIf { report.ops[index][pc] } ?: return@flatMap emptyList()
        val counts = episodes[index].coverage.options.filterKeys { it.interaction == question }
        val line = episode.sources.refs[pc].line
        counts
            .filterValues {
                it == 0
            }.keys
            .map { "e${episode.pack.header.episode}:$line, option ${it.option.inc()} is never given" }
    }

private const val NONE = 0
