package studio.engine.sitting

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.paper.WrittenPaper
import studio.engine.query.MediaProjection
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.storyTime
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.Sitting

/** One line of the record and the row it was taken from, or before which something was done. The [voice] stays in the engine. */
internal data class RecordLine(
    val seq: Int,
    val line: WrittenPaper.Line,
    val voice: String? = null,
)

/**
 * Everything said in the sitting as far as it has been revealed. The record is kept in the room and in the [places] where
 * the sitting's own lines stand: a text that comes in under the table is no testimony.
 */
internal fun recordLines(
    frame: SessionState,
    sitting: Sitting,
    proceedings: Proceedings? = frame.proceedings(sitting),
    places: Set<Ctx> =
        frame.view.pack
            ?.places(sitting)
            .orEmpty(),
): PersistentList<RecordLine> {
    val clerk = Clerk(frame, sitting)
    return proceedings
        ?.rows
        .orEmpty()
        .filter { it.context in places }
        .flatMap(clerk::take)
        .toPersistentList()
}

/** The room, and the chats in which the writer has let the sitting begin, given somebody the floor or put a question. */
internal fun EpisodePack.places(sitting: Sitting): Set<Ctx> {
    val anchors = sitting.floors.map { it.from } + sitting.moves.map { it.at } + sitting.from
    return anchors.mapNotNullTo(mutableSetOf(OpContext.InScene)) { place(it.pc) }
}

/** Every block of the script enters its place anew, so the last way in before a line is right on every road. */
private fun EpisodePack.place(pc: Int): Ctx? =
    (pc downTo ops.indices.first).firstNotNullOfOrNull { before ->
        when (val op = ops[before]) {
            is Op.Enter -> op.context
            is Op.Scene -> OpContext.InScene
            else -> null
        }
    }

/** Takes down row after row. Somebody goes on speaking within one narration, or within what one answer brought about. */
private class Clerk(
    frame: SessionState,
    private val sitting: Sitting,
) {
    private val words = frame.words()
    private val voices = frame.voices(sitting)
    private val speeches = RoomSpeeches(frame.view.raw.cast)
    private var answer: Input.Choose? = null

    fun take(row: Row): List<RecordLine> {
        if (row.answer == null || row.answer != answer || row.item is Item.Bubble) speeches.startAnew()
        answer = row.answer
        return when (val item = row.item) {
            is Item.Bubble -> {
                listOf(message(row.context, item))
            }

            is Item.Narration -> {
                item.beats
                    .flatMap(speeches::hear)
                    .filter(::isSeated)
                    .map { spoken(row.context, item, it) }
            }

            else -> {
                emptyList()
            }
        }
    }

    private fun isSeated(speech: RoomSpeech) = sitting.seats.any { it.who == speech.who }

    private fun message(
        place: Ctx,
        item: Item.Bubble,
    ): RecordLine {
        val number = voices.number(place, item.from)
        val by = item.from.takeIf { number == null }
        val line = WrittenPaper.Line(item.shownWords(words), by, item.storyTime, called = number)
        return RecordLine(item.seq, line, voices.speaker(place, item.from))
    }

    /** In the chat of a number its number stands over everything, also over what is told there under some name. */
    private fun spoken(
        place: Ctx,
        item: Item.Narration,
        speech: RoomSpeech,
    ): RecordLine {
        val by = speech.who.takeIf { voices.number(place, it) == null }
        val called = speech.called.takeUnless { voices.isPlayer(speech.who) }
        return RecordLine(
            item.seq,
            WrittenPaper.Line(speech.words, by, item.at, called = called),
            voices.speaker(place, speech.who),
        )
    }
}

/** The lines as they stand on the paper. The time is in the margin, and only where it changes. */
internal fun List<RecordLine>.onPaper(): PersistentList<WrittenPaper.Line> {
    var last: StoryInstant? = null
    return map { (_, line) ->
        val time = line.at?.takeIf { it != last }
        last = time ?: last
        line.with(at = time)
    }.toPersistentList()
}

internal fun WrittenPaper.Line.with(
    at: StoryInstant? = this.at,
    struck: Boolean = this.struck,
    mark: String? = this.mark,
): WrittenPaper.Line = WrittenPaper.Line(text, by, at, struck, says, mark, called)

/** A voice note or a picture is named, with its caption. What its transcript holds is not on the screen, so it is not here. */
internal fun Item.Bubble.shownWords(words: Lexicon): String =
    (body as? Body.Text)?.text
        ?: MediaProjection(words).revealed(visible = true) { Op.Say(from, body) }?.text.orEmpty()
