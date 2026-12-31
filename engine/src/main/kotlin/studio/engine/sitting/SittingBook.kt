package studio.engine.sitting

import kotlinx.collections.immutable.toPersistentList
import studio.engine.paper.WrittenPaper
import studio.engine.session.SessionState
import studio.engine.world.Answered
import studio.engine.world.Ctx
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.Lexicon
import studio.script.model.Cast
import studio.script.model.Words
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.Presentation
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import studio.script.model.story.places

/** The sittings of one pack, and what never changes about them. */
internal class SittingBook(
    val pack: EpisodePack,
    language: String? = null,
) {
    /** What the clerk writes with. Read once: it is the whole lexicon of one language. */
    val lexicon: Lexicon by lazy { if (language == null) RecordWords.english else Words.of(language) }
    private val sittings =
        Sittings.TABLE
            .of(pack)
            .orEmpty()
            .entries
            .map { (id, sitting) -> BookedSitting(id, sitting, pack) }
            .sortedByDescending { it.sitting.from.pc }

    /** Where each question is asked. */
    val asks by lazy(pack::asks)

    /** The sitting that is going on, until something after it is on the screen. */
    fun open(
        frame: SessionState,
        files: FileDirectory? = null,
    ): SittingReading? {
        val (entry, proceedings) = begun(frame).firstOrNull() ?: return null
        return if (proceedings.left) null else SittingReading(this, frame, entry, proceedings, files)
    }

    /** The record of every sitting he has seen begin, finished or not, and the row it has come to. */
    fun records(
        frame: SessionState,
        files: FileDirectory?,
    ): List<Pair<Int, WrittenPaper>> =
        begun(frame)
            .map { (entry, proceedings) ->
                val reading = SittingReading(this, frame, entry, proceedings, files)
                proceedings.rows
                    .last()
                    .item.seq to reading.view.record
            }.toList()

    /** The latest first. */
    private fun begun(frame: SessionState): Sequence<Pair<BookedSitting, Proceedings>> =
        sittings.asSequence().mapNotNull { entry -> frame.proceedings(entry.sitting, asks)?.let { entry to it } }
}

internal class BookedSitting(
    val id: String,
    val sitting: Sitting,
    private val pack: EpisodePack,
) {
    val moves: List<PlayedMove> = pack.played(sitting)
    val places: Set<Ctx> = pack.places(sitting)
    private var veiled: Set<ContactId>? = null

    /** Read once: one title has one cast. */
    fun veiled(cast: Cast): Set<ContactId> = veiled ?: pack.veiled(sitting, cast).also { veiled = it }
}

/** One sitting at one frame. */
internal class SittingReading(
    val book: SittingBook,
    val frame: SessionState,
    private val entry: BookedSitting,
    private val proceedings: Proceedings,
    files: FileDirectory?,
) {
    val sitting = entry.sitting
    private val words = frame.words(book.lexicon)
    val names = PaperNames(frame, files, words)
    private val marks = RecordMarks(frame, book.pack, entry, names, words)
    private val taken = takenDown(frame, sitting, proceedings, entry.places, words)
    private val said = taken.lines
    private val record = written()

    val view: SittingView = read()

    private fun written(): List<RecordLine> {
        val record = said.toMutableList()
        marks.write(record, proceedings)
        sitting.custody?.overLine(proceedings.rows, words.text(RecordWords.HOURS_OVER))?.let(record::insert)
        return record
    }

    private fun read(): SittingView {
        val outcome = if (proceedings.over) outcome() else null
        val lines = record.onPaper().addingAll(listOfNotNull(outcome?.let { WrittenPaper.Line(it) }))
        val seats = sitting.seats.toPersistentList()
        // Nobody rises from an empty room and names himself. Its page stays as it was when the last word was said.
        val until =
            proceedings.rows
                .lastOrNull()
                ?.item
                ?.seq
                ?.takeIf { proceedings.left } ?: Int.MAX_VALUE
        val called = frame.seatNames(sitting, said, entry.veiled(frame.view.raw.cast), until)
        val room = WrittenPaper.Room(seats, called)
        val id = AssetId("record.${entry.id}")
        val paper =
            WrittenPaper(id, WrittenPaper.Kind.RECORD, sitting.name, frame.episode, lines, room = room)
        return SittingView(
            id = entry.id,
            name = sitting.name,
            kind = sitting.kind,
            seats = seats,
            floor = floor(),
            speaker = said.lastOrNull()?.line?.by,
            record = paper,
            exhibits = marks.exhibits.toPersistentList(),
            move = move(),
            custody = sitting.custody?.at(frame.view.storyClock),
            outcome = outcome,
            called = called,
            asked = record.indexOfLast(marks::opposes).takeIf { it in record.indices },
            asides = taken.asides(record),
        )
    }

    /** A question has no row. It has been reached when it is open, for the machine stands at it, or when it was answered. */
    private fun floor(): ContactId? {
        val rows = proceedings.rows.mapNotNull { it.pc }
        val answered =
            entry.moves.filter { move ->
                frame.answers(move.ask).any { it.seq <= frame.view.revealed.inc() }
            }
        val open =
            listOfNotNull(
                frame.view.raw.cursor.pc
                    .takeIf { frame.interaction != null },
            )
        val reached = (rows + open + answered.map { it.pc }).maxOrNull() ?: return null
        return sitting.floors
            .filter { it.from.pc <= reached }
            .maxByOrNull { it.from.pc }
            ?.who
    }

    private fun move(): SittingView.Move? {
        val tool = frame.interaction?.takeIf { it.present == Presentation.TOOL }
        return listOfNotNull(tool, frame.window, frame.interaction)
            .firstNotNullOfOrNull { open -> entry.moves.firstOrNull { it.ask == open.index } }
            ?.let { SittingView.Move(it.ask, it.kind, it.voices, book.pack.silence(it.ask)) }
    }

    private fun outcome(): String? {
        val flags = settled()
        return sitting.degrees.firstOrNull { it.whenever?.holds(flags) ?: true }?.words
    }

    /** What stood when the sitting closed. An answer given after it cannot turn the outcome, now or when it is read again. */
    private fun settled(): Set<FlagId> {
        val world = frame.view.raw
        val (before, after) =
            book.asks.entries
                .partition { it.value < sitting.until.pc }

        fun List<Map.Entry<Int, Int>>.flags() =
            flatMap { (ask, _) ->
                val options = book.pack.interactions[ask].options
                world.pending
                    .attempt(ask)
                    .tried
                    .flatMap { options[it].flags }
            }.toSet()
        return world.flags - (after.flags() - before.flags())
    }
}

/** The player's answers to a question in order, also one whose place is not on the screen yet. */
internal fun SessionState.answers(ask: Int): List<Answered> =
    view.raw.pending
        .attempt(ask)
        .answers
