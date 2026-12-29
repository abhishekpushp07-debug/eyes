package studio.sim

import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

/**
 * Why a season played by the robot is not finished yet: somebody got stuck, a passage nobody entered, an option nobody
 * could give. A sentence names a place in the script and never a word of the story.
 *
 * [closed] are places the writer shut on purpose, as `s1.e4:120`. One that is entered after all is named too, and one that
 * is no line of a played episode, so that the list cannot rot.
 */
internal fun PlaytestResult.unfinished(
    played: List<LoweredEpisode>,
    closed: Set<String> = emptySet(),
): List<String> {
    val places = played.map { episode -> episode.sources.refs.mapTo(sortedSetOf()) { it.line } }
    val lines = played.zip(places).flatMap { (episode, own) -> own.map { "${episode.pack.address}:$it" } }
    return (closed - lines.toSet()).map {
        "$it is said to be closed, and it is no line of an episode that was played"
    } +
        played.flatMapIndexed { index, episode ->
            val name = episode.pack.address
            val never =
                content[index]
                    .run { dead + rare }
                    .flatMap { it.lines }
                    .filter(
                        places[index]::contains,
                    ).toSortedSet()
            val shut = places[index].filterTo(mutableSetOf()) { "$name:$it" in closed }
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
}

/** Only questions that were asked: behind a passage nobody entered every option is missing for that one reason. */
private fun PlaytestResult.ungiven(
    index: Int,
    episode: LoweredEpisode,
): List<String> =
    episode.pack.ops.withIndex().flatMap { (pc, op) ->
        val question = (op as? Op.Ask)?.interaction?.takeIf { report.ops[index][pc] } ?: return@flatMap emptyList()
        val counts = episodes[index].coverage.options
        val place = "${episode.pack.address}:${episode.sources.refs[pc].line}"
        counts.keys
            .filter {
                it.interaction == question && counts[it] == NONE
            }.map { "$place, option ${it.option.inc()} is never given" }
    }

/** The episode in names that a writer reads, such as `s1.e3`. */
internal val EpisodePack.address: String get() = "${header.season}.e${header.episode}"

private const val NONE = 0
