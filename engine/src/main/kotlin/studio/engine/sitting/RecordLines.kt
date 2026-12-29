package studio.engine.sitting

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.paper.WrittenPaper
import studio.engine.query.MediaProjection
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.engine.world.storyTime
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.Sitting

/** One line of the record and the row it was taken from. */
internal class RecordLine(
    val seq: Int,
    val line: WrittenPaper.Line,
)

/** Everything said in the sitting as far as it has been revealed. */
internal fun recordLines(
    frame: SessionState,
    sitting: Sitting,
): PersistentList<RecordLine> {
    val pack = frame.view.pack ?: return persistentListOf()
    val rows = frame.proceedings(sitting, Origins(pack))?.rows ?: return persistentListOf()
    return rows.spokenLines(sitting, frame.words()).withMargin()
}

/** The record is kept where the sitting began and in the room. A text that comes in under the table is no testimony. */
internal fun List<Row>.spokenLines(
    sitting: Sitting,
    words: Lexicon,
): List<RecordLine> {
    val home = first().context
    return filter { it.context == home || it.context == OpContext.InScene }.flatMap { row ->
        when (val item = row.item) {
            is Item.Bubble -> {
                listOf(WrittenPaper.Line(item.shownWords(words), item.from, item.storyTime))
            }

            is Item.Narration -> {
                item.beats
                    .mapNotNull { spoken(it, sitting.seats) }
                    .map { WrittenPaper.Line(it.words, it.who, item.at) }
            }

            else -> {
                emptyList()
            }
        }.map { RecordLine(row.item.seq, it) }
    }
}

/** The time stands in the margin, and only where it changes. */
internal fun List<RecordLine>.withMargin(): PersistentList<RecordLine> {
    var last: StoryInstant? = null
    return map { entry ->
        val line = entry.line
        val time = line.at?.takeIf { it != last }
        last = time ?: last
        RecordLine(entry.seq, WrittenPaper.Line(line.text, line.by, time, line.struck, line.says))
    }.toPersistentList()
}

/** A voice note or a picture is named, with its caption. What its transcript holds is not on the screen, so it is not here. */
internal fun Item.Bubble.shownWords(words: Lexicon): String =
    (body as? Body.Text)?.text
        ?: MediaProjection(words).revealed(visible = true) { Op.Say(from, body) }?.text.orEmpty()

internal fun SessionState.words(): Lexicon = Lexicon.layered(Lexicons.defaults, Lexicon(view.raw.lexicon))
