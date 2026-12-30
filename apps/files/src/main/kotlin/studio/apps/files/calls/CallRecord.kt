package studio.apps.files.calls

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.Graphemes
import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadKind
import studio.script.model.ir.FileContent
import studio.script.model.ir.LogRowTarget
import studio.script.model.words.P67Words

/** A cell the player has touched. It names the row and not the words, so its value is always one that is on the paper. */
internal data class Cell(
    val row: Int,
    val column: Int,
)

/**
 * One line of the operator's list under its [number] on the paper. [folded] lines lie hidden between it and the last.
 * [name] is whom the phone knows under the number of the call.
 */
internal data class CallRow(
    val number: Int,
    val time: StoryClock,
    val cells: ImmutableList<String>,
    val name: String? = null,
    val folded: Int = NOTHING,
) {
    val printed: String get() = (listOf(time.format()) + cells.indices.map { shown(it) }).joinToString(" · ")

    /** The name stands before the number and never in its place: two numbers of one person are two clues. */
    fun shown(
        column: Int,
        between: String = " ",
    ): String = if (column == NUMBER && name != null) name + between + cells[column] else cells[column]

    /** A missed call has no length. There is nothing to touch in an empty cell. */
    fun says(column: Int): Boolean = cells[column] != BLANK
}

/** What can be done with a row. A finger and a screen reader get the same list. */
internal sealed interface CallAct {
    /** Leave only the rows that say the same, or bring the others back. */
    data class Fold(
        val cell: Cell,
    ) : CallAct

    data class Keep(
        val rows: PersistentList<LogRowTarget>,
        val keep: Boolean = true,
    ) : CallAct

    /** Take the row in hand to answer with it. */
    data class Hold(
        val row: Int,
    ) : CallAct
}

/**
 * What the player has done with the paper. [kept] is null where nothing can be kept, [asked] while a row can be handed
 * in. Without [room] in his notebook he can only let go.
 */
internal data class CallState(
    val touched: PersistentList<Cell> = persistentListOf(),
    val kept: ImmutableSet<Int>? = null,
    val asked: Boolean = false,
    val room: Boolean = true,
)

/** An operator's list of calls. It never changes; what the player has touched says which rows are left. */
internal class CallRecord private constructor(
    private val file: AssetId,
    val rows: ImmutableList<CallRow>,
    private val words: Lexicon,
) {
    val headings: ImmutableList<String> = HEADINGS.map { words.text(it) }.toPersistentList()

    /** The words that say how wide each column is: number, time and all that is printed. */
    val widest: ImmutableList<ImmutableList<String>> =
        listOf(listOf("${rows.size}"), listOf(rows.first().time.format()))
            .plus(headings.mapIndexed { column, heading -> rows.map { it.shown(column) } + heading })
            .map { it.widest() }
            .toPersistentList()

    /** The words of a touched cell, as they stand on the paper and above it. */
    fun value(cell: Cell): String = rows[cell.row.dec()].shown(cell.column)

    /** What still lies on this paper of [touched], for a paper that is opened again. */
    fun known(touched: Collection<Cell>): PersistentList<Cell> =
        touched
            .filter { rows.getOrNull(it.row.dec())?.run { it.column in cells.indices && says(it.column) } == true }
            .toPersistentList()

    fun target(row: Int): LogRowTarget = LogRowTarget(file, row)

    /** The rows that say the same as every touched cell. There is always one: the row that was touched. */
    fun left(touched: Collection<Cell>): ImmutableList<CallRow> {
        val wanted = touched.map { it.column to rows[it.row.dec()].cells[it.column] }
        var last = NOTHING
        return rows
            .filter { row -> wanted.all { (column, value) -> row.cells[column] == value } }
            .map { row -> row.copy(folded = row.number.dec() - last).also { last = row.number } }
            .toPersistentList()
    }

    /** In a column that is already folded every row left says the same, so another touch there lets it go. */
    fun touch(
        touched: PersistentList<Cell>,
        cell: Cell,
    ): PersistentList<Cell> =
        touched.firstOrNull { it.column == cell.column }?.let { touched.removing(it) } ?: touched.adding(cell)

    /**
     * Everything that is left, in one act. One row has its own mark, and more than a handful is no find: it would fill
     * the notebook with one touch.
     */
    fun keepLeft(state: CallState): CallAct.Keep? {
        val left = left(state.touched)
        if (state.touched.isEmpty() || left.size !in PAIR..HANDFUL) return null
        return left.keep(state)
    }

    private fun List<CallRow>.keep(state: CallState): CallAct.Keep? {
        val kept = state.kept ?: return null
        val more = any { it.number !in kept }
        return CallAct.Keep(map { target(it.number) }.toPersistentList(), more).takeIf { state.room || !more }
    }

    /** Which rows of this paper are among the kept ones. */
    fun kept(rows: Collection<LogRowTarget>): ImmutableSet<Int> =
        rows.filter { it.file == file }.map { it.number }.toImmutableSet()

    /** The mark at the edge first, then the answer, then the cells in the order of the paper. */
    fun acts(
        row: CallRow,
        state: CallState,
    ): ImmutableList<Pair<String, CallAct>> {
        val keep = listOf(row).keep(state)?.let { words.text(it) to it }
        val hold = CallAct.Hold(row.number).takeIf { state.asked }?.let { words.text(LexKeys.EVIDENCE_USE) to it }
        val folds =
            row.cells.indices.filter(row::says).map { column ->
                val cell = Cell(row.number, column)
                (if (state.touched.any { it.column == column }) off(cell) else only(cell)) to CallAct.Fold(cell)
            }
        return (listOfNotNull(keep, hold) + folds).toPersistentList()
    }

    private fun only(cell: Cell) = words.text(P67Words.CALL_ONLY, "value" to spoken(cell))

    fun off(cell: Cell): String = words.text(P67Words.CALL_OFF, "value" to spoken(cell))

    /** A row as it is heard: its number on the paper first, then its cells in the order of the paper. */
    fun heard(row: CallRow): String {
        val number = words.text(P67Words.CALL_ROW, "number" to "${row.number}")
        val cells =
            row.cells.indices
                .filter(row::says)
                .map { spoken(Cell(row.number, it)) }
        return (listOf(number, row.time.format()) + cells).joinToString()
    }

    /** A length is said as a length, a number digit by digit: nobody recognises forty thousand one hundred. */
    private fun spoken(cell: Cell): String {
        val row = rows[cell.row.dec()]
        val value = row.cells[cell.column]
        return when (cell.column) {
            NUMBER -> {
                val digits = value.filterNot(Char::isWhitespace).toList().joinToString(" ")
                listOfNotNull(row.name, if (DIGITS.matches(value)) digits else value).joinToString()
            }

            LENGTH -> {
                SPAN.matchEntire(value)?.let { length(it.destructured.toList().map(String::toIntOrNull)) } ?: value
            }

            else -> {
                value
            }
        }
    }

    private fun length(parts: List<Int?>): String {
        val (hours, minutes, seconds) = parts.map { it ?: NOTHING }
        val whole = hours * HOUR + minutes
        val key = if (whole == NOTHING) P67Words.CALL_SECONDS else P67Words.CALL_MINUTES
        return words.text(key, "minutes" to "$whole", "seconds" to "$seconds")
    }

    companion object {
        /**
         * Null for a register that does not call itself a call record. The record itself says which numbers are `saved`,
         * and for whom. The name is seen only when that contact is among [people], whom the player can talk to: how the
         * script calls somebody is no knowledge of the player.
         */
        fun read(
            file: AssetId,
            record: JsonObject?,
            words: Lexicon,
            people: Map<String, String> = emptyMap(),
        ): CallRecord? {
            if ((record?.get("form") as? JsonPrimitive)?.content != "calls") return null
            val table =
                FileContent.Log.Table
                    .read(record)
                    ?.rows
                    .orEmpty()
            if (table.isEmpty() || table.any { it.cells.size != HEADINGS.size.dec() }) return null
            val saved = record["saved"] as? JsonObject
            val rows =
                table.mapIndexed { index, row ->
                    val way = WAYS[row.text]?.let { words.text(it) } ?: row.text
                    val cells = (listOf(way) + row.cells).toPersistentList()
                    val whom = (saved?.get(cells[NUMBER]) as? JsonPrimitive)?.content
                    CallRow(index.inc(), row.time, cells, people[whom])
                }
            return CallRecord(file, rows.toPersistentList(), words)
        }
    }
}

/** Plain letters are all of one width, so the longest word stands for them. Any other script has to be measured. */
private fun List<String>.widest(): ImmutableList<String> {
    val words = flatMap { it.split(' ') }.mapTo(mutableSetOf()) { Graphemes.take(it, WRAP) }
    val (plain, others) = words.partition { word -> word.all { it <= PLAIN } }
    return (others + listOfNotNull(plain.maxByOrNull { it.length })).toPersistentList()
}

/** Everybody the player has a conversation of his own with, by contact id: the names that stand in his phone. */
internal fun Cast.people(open: Collection<ThreadId>): Map<String, String> {
    val partners = threads.filter { it.id in open && it.kind in DIRECT }.flatMap { it.members }
    return contacts
        .filter { it.kind == ContactKind.PERSON && it.id in partners }
        .associate { it.id.value to it.name }
}

/** "Keep" or "Let go" for one row, "Keep these 4" for several. */
internal fun Lexicon.text(act: CallAct.Keep): String =
    if (act.rows.size == ALONE) {
        text(if (act.keep) P67Words.KEEP else P67Words.LET_GO)
    } else {
        text(if (act.keep) P67Words.KEEP_ALL else P67Words.LET_ALL_GO, "count" to "${act.rows.size}")
    }

internal fun Lexicon.left(count: Int): String =
    if (count == ALONE) text(P67Words.CALL_LEFT_ONE) else text(P67Words.CALL_LEFT, "count" to "$count")

/** Name and number stand in one cell, one under the other. */
internal const val LINE = "\n"
private const val NUMBER = 1
private const val LENGTH = 2
private val HEADINGS = listOf(P67Words.CALL_WAY, P67Words.CALL_NUMBER, P67Words.CALL_LASTS, P67Words.CALL_TOWER)
private val WAYS = mapOf("out" to P67Words.CALL_OUT, "in" to P67Words.CALL_IN, "missed" to P67Words.CALL_MISSED)
private val SPAN = Regex("""(?:(\d+):(?=\d\d:))?(\d+):(\d\d)""")
private val DIGITS = Regex("""\+?\d[\d ]{3,}""")
private val DIRECT = setOf(ThreadKind.CHAT, ThreadKind.SMS)
private const val BLANK = "–"
private const val HOUR = 60
private const val NOTHING = 0
private const val ALONE = 1
private const val PAIR = 2
private const val HANDFUL = 12
private const val WRAP = 12
private const val PLAIN = '~'
