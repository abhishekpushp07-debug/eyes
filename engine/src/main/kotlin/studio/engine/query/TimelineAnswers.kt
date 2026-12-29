package studio.engine.query

import studio.kernel.StoryInstant
import studio.script.model.ir.Target
import studio.script.model.story.Gap
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable.Clock

/** He can hand in only a silence that stands on his own line, with some of the clocks he knows turned. */
internal fun Timelines.Board.holdsSilence(
    from: StoryInstant,
    to: StoryInstant,
    lane: LaneId?,
): Boolean =
    settings(lane).any { set -> gaps(set).any { it.at == from && it.until == to && (lane == null || it.lane == lane) } }

/** Two different things, both of them on the line. */
internal fun Timelines.Board.holdsPair(sources: List<Target>): Boolean =
    sources.size == PAIR && sources.distinct().size == PAIR && entries.map { it.source }.containsAll(sources)

/**
 * The same silence between the same two things is [right] once these clocks are turned too. They are the fewest that do
 * it, and they are only names: which way a clock is wrong stands in the sentence he has read.
 */
internal fun Timelines.Board.forgotten(
    marked: Gap,
    set: Set<String>,
    right: (Gap) -> Boolean,
): List<Clock> {
    val turned =
        settings(marked.lane)
            .map { it - set }
            .filter { more -> gaps(set + more).any { it.sources == marked.sources && right(it) } }
            .minByOrNull { it.size }
    return clocks.filter { it.id in turned.orEmpty() }
}

/** Every way in which the known clocks that print something on this lane can stand. */
private fun Timelines.Board.settings(lane: LaneId?): List<Set<String>> {
    val printed = entries.filter { lane == null || it.fact.lane == lane }.mapNotNullTo(mutableSetOf()) { it.clock }
    val dials = clocks.map { it.id }.filter { it in printed }.take(MOST_CLOCKS)
    return dials.fold(listOf(emptySet())) { all, id -> all + all.map { it + id } }
}

private const val PAIR = 2

/** More clocks on one lane than anybody can keep in his head. Each doubles the work. */
private const val MOST_CLOCKS = 8
