package studio.engine.sitting

import studio.engine.paper.WrittenPaper
import studio.engine.world.storyTime
import studio.kernel.StoryInstant
import studio.script.model.story.Sitting

/** Story minutes until the person must go. Only the writer's lines move them: no real time runs here and nothing expires. */
internal fun Sitting.Custody.at(clock: StoryInstant?): SittingView.Custody {
    val now = maxOf(clock ?: since, since)
    return SittingView.Custody(who, until, maxOf(until - now, NO_TIME).toInt())
}

/** The hour itself is one line of the record, before the first thing that happens after it. It is read, not remembered. */
internal fun Sitting.Custody.overLine(
    rows: List<Row>,
    words: String,
): RecordLine? {
    val first = rows.firstOrNull { row -> row.item.storyTime?.let { it >= until } == true } ?: return null
    return RecordLine(first.item.seq, WrittenPaper.Line(words, at = until))
}

/** Something that happened before the row with its number stands before that row. */
internal fun MutableList<RecordLine>.insert(line: RecordLine) {
    val place = indexOfFirst { it.seq >= line.seq }
    add(if (place in indices) place else size, line)
}

private const val NO_TIME = 0L
