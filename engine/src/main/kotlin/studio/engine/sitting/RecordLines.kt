package studio.engine.sitting

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.sceneWords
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
import studio.script.model.ir.Op
import studio.script.model.story.RoomSpeech
import studio.script.model.story.RoomSpeeches
import studio.script.model.story.Sitting
import studio.script.model.story.places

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
): PersistentList<RecordLine> = takenDown(frame, sitting, proceedings, places, frame.words()).lines

/** What is said is on the record. What only happens, he sees and the clerk does not write. */
internal class TakenDown(
    val lines: PersistentList<RecordLine>,
    private val seen: List<Seen>,
) {
    /** [said] counts the lines of the same row that came before it. */
    class Seen(
        val seq: Int,
        val said: Int,
        val words: String,
    )

    /** Each at its place in the finished [record], after what was done there and before what was said later. */
    fun asides(record: List<RecordLine>): PersistentList<SittingView.Aside> =
        seen
            .map { aside ->
                val before = record.count { it.seq < aside.seq || (it.seq == aside.seq && it.line.mark != null) }
                SittingView.Aside(before + aside.said, aside.words)
            }.toPersistentList()
}

internal fun takenDown(
    frame: SessionState,
    sitting: Sitting,
    proceedings: Proceedings?,
    places: Set<Ctx>,
    words: Lexicon,
): TakenDown {
    val clerk = Clerk(frame, sitting, words)
    val lines =
        proceedings
            ?.rows
            .orEmpty()
            .filter { it.context in places }
            .flatMap(clerk::take)
    return TakenDown(lines.toPersistentList(), clerk.seen)
}

/** Takes down row after row. Somebody goes on speaking within one narration, or within what one answer brought about. */
private class Clerk(
    frame: SessionState,
    private val sitting: Sitting,
    private val words: Lexicon,
) {
    private val voices = frame.voices(sitting)
    private val speeches = RoomSpeeches(frame.view.raw.cast)
    private var answer: Input.Choose? = null
    val seen = mutableListOf<TakenDown.Seen>()

    fun take(row: Row): List<RecordLine> {
        if (row.answer == null || row.answer != answer || row.item is Item.Bubble) speeches.startAnew()
        answer = row.answer
        return when (val item = row.item) {
            is Item.Bubble -> {
                listOf(message(row.context, item))
            }

            is Item.Narration -> {
                val said = mutableListOf<RecordLine>()
                for (beat in item.beats) {
                    val heard = speeches.hear(beat).filter(::isSeated)
                    val (before, after) = beat.unspoken(heard)
                    see(item.seq, said.size, before)
                    heard.mapTo(said) { spoken(row.context, item, it) }
                    see(item.seq, said.size, after)
                }
                said
            }

            is Item.Pill -> {
                see(item.seq, NOTHING_SAID, item.sceneWords().orEmpty())
                emptyList()
            }

            else -> {
                emptyList()
            }
        }
    }

    private fun see(
        seq: Int,
        said: Int,
        words: String,
    ) {
        if (words.any(Char::isLetter)) seen += TakenDown.Seen(seq, said, words)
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

/** What stands in a beat before the first of these speeches, and all the rest around them. Its time is in the margin already. */
private fun String.unspoken(speeches: List<RoomSpeech>): Pair<String, String> {
    val text = trim()
    val said = speeches.flatMap { it.places }.sortedBy { it.first }
    val first = said.firstOrNull() ?: return text to ""
    val starts = said.map { it.last.inc() }
    val ends = said.drop(starts.indices.first.inc()).map { it.first } + text.length
    val rest = starts.zip(ends) { from, to -> text.substring(from, to).trim(*GAPS) }
    return text.take(first.first).trim(*GAPS) to rest.filter { it.isNotEmpty() }.joinToString(" ")
}

private val GAPS = charArrayOf(' ', '·')
private const val NOTHING_SAID = 0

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
