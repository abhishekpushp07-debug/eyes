package studio.engine.sitting

import kotlinx.collections.immutable.toPersistentList
import studio.engine.paper.WrittenPaper
import studio.engine.session.SessionState
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.InteractionDef
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import studio.script.model.story.option
import studio.script.model.story.question

/** The sittings of one pack, and what never changes about them. */
internal class SittingBook(
    val pack: EpisodePack,
) {
    private val sittings =
        Sittings.TABLE
            .of(pack)
            .orEmpty()
            .entries
            .sortedByDescending { it.value.from.pc }
    val origins by lazy { Origins(pack) }
    private val moves = sittings.associate { (id, sitting) -> id to sitting.moves.mapNotNull(::asked) }

    fun moves(id: String): List<AskedMove> = moves.getValue(id)

    private fun asked(move: Sitting.Move): AskedMove? =
        pack.question(move)?.let { AskedMove(move, it, pack.interactions[it]) }

    /** The sitting that is going on, until something after it is on the screen. */
    fun open(
        frame: SessionState,
        files: FileDirectory? = null,
        answers: (Int) -> List<Answered> = { emptyList() },
    ): SittingReading? {
        for ((id, sitting) in sittings) {
            val proceedings = frame.proceedings(sitting, origins) ?: continue
            return if (proceedings.left) null else SittingReading(this, frame, id, sitting, proceedings, files, answers)
        }
        return null
    }
}

/** A move at its question, with the options the writer named by their first words. */
internal class AskedMove(
    val move: Sitting.Move,
    val ask: Int,
    question: InteractionDef,
) {
    val options = question.options
    val strikes = move.strikes.mapNotNull(question::option)
    val answers = move.answers.groupBy { question.option(it.option) }
}

/** One sitting at one frame. [answers] are the player's to a question, in order, also those not yet on the screen. */
@Suppress("LongParameterList")
internal class SittingReading(
    private val book: SittingBook,
    private val frame: SessionState,
    private val id: String,
    val sitting: Sitting,
    private val proceedings: Proceedings,
    files: FileDirectory?,
    answers: (Int) -> List<Answered>,
) {
    private val given = book.moves(id).associateWith { answers(it.ask) }
    private val words = frame.words()
    val names = PaperNames(frame, files, words)
    val view: SittingView = read()

    private fun read(): SittingView {
        val record = recordLines(frame, sitting, proceedings).toMutableList()
        val speaker = record.lastOrNull()?.line?.by
        val marks = RecordMarks(frame, book.pack, sitting, names, words)
        marks.write(record, proceedings, given)
        val custody = sitting.custody
        custody?.overLine(proceedings.rows, words.text(RecordWords.HOURS_OVER))?.let(record::insert)
        val outcome = if (proceedings.over) outcome() else null
        val lines = record.onPaper().addingAll(listOfNotNull(outcome?.let { WrittenPaper.Line(it) }))
        val paper = WrittenPaper(AssetId("record.$id"), WrittenPaper.Kind.RECORD, sitting.name, frame.episode, lines)
        return SittingView(
            id = id,
            name = sitting.name,
            kind = sitting.kind,
            seats = sitting.seats.toPersistentList(),
            floor = floor(),
            speaker = speaker,
            record = paper,
            exhibits = marks.exhibits.toPersistentList(),
            move = move(),
            custody = custody?.at(frame.view.storyClock),
            outcome = outcome,
        )
    }

    /** A question has no row. It has been reached when it is open, for the machine stands at it, or when it was answered. */
    private fun floor(): ContactId? {
        val rows = proceedings.rows.mapNotNull { it.origin?.pc }
        val answered = given.filterValues { all -> all.any { it.seq <= frame.view.revealed.inc() } }.keys
        val open =
            listOfNotNull(
                frame.view.raw.cursor.pc
                    .takeIf { frame.interaction != null },
            )
        val reached = (rows + open + answered.map { it.move.at.pc }).maxOrNull() ?: return null
        return sitting.floors
            .filter { it.from.pc <= reached }
            .maxByOrNull { it.from.pc }
            ?.who
    }

    private fun move(): SittingView.Move? {
        val open = frame.interaction?.index ?: return null
        return given.keys.firstOrNull { it.ask == open }?.let { SittingView.Move(open, it.move.kind, it.move.voices) }
    }

    private fun outcome(): String? {
        val flags = settled()
        return sitting.degrees.firstOrNull { it.whenever?.holds(flags) ?: true }?.words
    }

    /** What stood when the sitting closed. An answer given after it cannot turn the outcome, now or when it is read again. */
    private fun settled(): Set<FlagId> {
        val world = frame.view.raw
        val (before, after) =
            book.origins.asks.entries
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
