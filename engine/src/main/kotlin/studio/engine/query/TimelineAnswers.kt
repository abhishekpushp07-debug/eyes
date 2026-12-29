package studio.engine.query

import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.matches
import studio.engine.vm.matchingOption
import studio.kernel.StoryInstant
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target
import studio.script.model.story.Gap
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable.Clock

internal fun TitleSession.forgottenClocks(
    frame: SessionState,
    marked: Gap,
    set: Set<String>,
): List<Clock> {
    val question = frame.interaction?.takeIf { it.tool == TIMELINE } ?: return emptyList()
    val definition =
        frame.view.pack
            ?.interactions
            ?.getOrNull(question.index) ?: return emptyList()
    return nightLine(frame, all = false).forgotten(marked, set) { gap ->
        definition.matchingOption(gap.answer)?.let { definition.options[it].result } == ChoiceResult.RIGHT
    }
}

/**
 * Hands in a silence or a pair. What does not stand on his own line is refused, as if he had not marked it. A true pair
 * where a silence was asked for is a miss, so that the thread always answers his thumb.
 */
internal fun TitleSession.answerOnLine(
    frame: SessionState,
    input: Input.Submit,
    miss: (SessionState) -> Unit,
    send: (Input.Submit) -> Unit,
): Boolean {
    val question = frame.interaction?.takeIf { it.tool == TIMELINE && it.index == input.interaction } ?: return false
    if (input.saved || !standsOnLine(frame, input.target)) return false
    val options =
        frame.view.pack
            ?.interactions
            ?.getOrNull(question.index)
            ?.options
            .orEmpty()
    if (options.any { option -> option.targets.any { it::class == input.target::class } }) {
        return routeAnswer(frame, input, miss, send)
    }
    miss(frame)
    return true
}

/** What he marks must stand on his own line. The list of last resort may also name what he could have kept. */
internal fun TitleSession.standsOnLine(
    frame: SessionState,
    target: Target,
    listed: Boolean = false,
): Boolean {
    val board = nightLine(frame, listed)
    return when (target) {
        is SpanTarget -> board.holdsSilence(target.from, target.to, target.lane?.let(::LaneId))
        is SetOf -> board.holdsPair(target.items.toList())
        else -> false
    }
}

/** The message of an option as it can be read, in full. */
internal fun TitleSession.lineMessage(
    frame: SessionState,
    message: Target.Message,
): Target? =
    nightLine(frame, all = true)
        .entries
        .firstOrNull { message.matches(it.source) }
        ?.source

private fun TitleSession.nightLine(
    frame: SessionState,
    all: Boolean,
): Timelines.Board =
    frame.view.pack
        ?.let(Timelines::of)
        ?.board(this, frame, all) ?: Timelines.EMPTY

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
            .filter { more -> silences(marked, set + more).any(right) }
            .minByOrNull { it.size }
    return clocks.filter { it.id in turned.orEmpty() }
}

/** The silence between the two things he marked, with these clocks turned. Another thing may share the minute of either. */
private fun Timelines.Board.silences(
    marked: Gap,
    set: Set<String>,
): List<Gap> {
    val laid = facts(set).filter { it.lane == marked.lane }
    val ends = laid.filter { it.source == marked.after.source }.map { it.until }
    val starts = laid.filter { it.source == marked.before.source }.map { it.at }
    return gaps(set).filter { it.lane == marked.lane && it.at in ends && it.until in starts }
}

/** Every way in which the known clocks that print something on this lane can stand. */
private fun Timelines.Board.settings(lane: LaneId?): List<Set<String>> {
    val printed = entries.filter { lane == null || it.fact.lane == lane }.mapNotNullTo(mutableSetOf()) { it.clock }
    val dials = clocks.map { it.id }.filter { it in printed }.take(MOST_CLOCKS)
    return dials.fold(listOf(emptySet())) { all, id -> all + all.map { it + id } }
}

/** The kind of question that is answered on the line. */
internal const val TIMELINE = "timeline"
private const val PAIR = 2

/** More clocks on one lane than anybody can keep in his head. Each doubles the work. */
private const val MOST_CLOCKS = 8
