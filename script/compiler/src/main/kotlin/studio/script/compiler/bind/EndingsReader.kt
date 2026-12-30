package studio.script.compiler.bind

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.kernel.EndingId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.script.compiler.check.MadeTables
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.lower.Written
import studio.script.model.story.EndingTable
import studio.script.model.story.StoryTable
import studio.script.model.story.Words

private const val ONE = 1

/** What the season comes to, `book/endings.toml`. The compiler turns it into the [EndingTable] of the last episodes. */
@Serializable
internal data class EndingBook(
    val after: Int,
    val ending: List<Row>,
    val epilogue: Boolean = false,
    /** Only a title of several seasons has to say it. */
    @Words(false) val season: String? = null,
) {
    /** The [rows] are alternatives. In one row a comma means "and". */
    @Serializable
    data class Row(
        @Words(false) val id: String,
        @Words val name: String,
        @SerialName("when")
        @Words(false) val rows: List<String>,
    )

    companion object {
        /** `book/endings.toml`. It is never packed as it is written. */
        val TABLE: StoryTable<EndingBook> = StoryTable("endings", serializer())
    }
}

/** From the last evening on every pack holds the whole table. No earlier one knows that there are several ends. */
internal fun makeEndings(
    input: SeasonInput,
    into: MadeTables,
) {
    val table = input.endings()?.getOrNull() ?: return
    input.episodes
        .map { it.pack.header.episode }
        .filter { it >= table.after }
        .forEach { into.put(it, EndingTable.TABLE, table) }
}

/** Null when nothing is written about the ends of this season. */
internal fun SeasonInput.endings(): Outcome<EndingTable>? {
    val book = books.of(EndingBook.TABLE) ?: return null
    val own = tree.season.id.value
    val seasons = source.manifest.seasons.map { it.id.value }
    val named = book.value.season ?: own.takeIf { seasons.size == ONE }
    return when (named) {
        own -> EndingsReader(this, book).read()
        null -> refused(book, "after", "Say which season ends like this, as in season = \"$own\"")
        !in seasons -> refused(book, "season", "This title has no season '$named'")
        else -> null
    }
}

private fun refused(
    book: Written<EndingBook>,
    path: String,
    message: String,
) = Outcome.Err(listOf(invalid(book.at(path), message)))

private class EndingsReader(
    private val input: SeasonInput,
    private val book: Written<EndingBook>,
) {
    private val after = book.value.after
    private val endings = book.value.ending
    private val rows = EndingRows(input.source, input.episodes.filter { it.pack.header.episode <= after })
    private val problems = mutableListOf<Problem>()

    fun read(): Outcome<EndingTable> {
        lastEvening()?.let { return refused(book, "after", it) }
        endings.forEachIndexed(::named)
        val written = endings.mapIndexed(::written)
        // With a fault in one row nobody knows what is left for the last one.
        val rest = if (problems.isEmpty() && endings.any { OTHERWISE in it.rows }) rest(written) else emptyList()
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        val table =
            endings.zip(
                written,
            ) { row, own -> EndingTable.Ending(EndingId(row.id), row.name, own.ifEmpty { rest }) }
        return Outcome.Ok(EndingTable(after, table, book.value.epilogue))
    }

    private fun lastEvening(): String? {
        val last = input.episodes.maxOf { it.pack.header.episode }
        val epilogue = book.value.epilogue
        if (last == if (epilogue) after.inc() else after) return null
        return if (epilogue) {
            "The epilogue is the episode behind the last one. This season has $last, so write after = ${last.dec()}"
        } else {
            "The season has $last episodes. Write after = $last, or epilogue = true if the last one comes weeks later"
        }
    }

    private fun named(
        index: Int,
        row: EndingBook.Row,
    ) {
        if (EndingId.of(row.id).getOrNull() == null) {
            problem("ending[$index].id", "'${row.id}' is no name for an ending: small letters, numbers and '-'")
        }
        if (endings.take(index).any { it.name == row.name }) {
            problem("ending[$index].name", "Two endings are called \"${row.name}\"")
        }
    }

    /** Empty for the one that takes what is left. */
    private fun written(
        index: Int,
        row: EndingBook.Row,
    ): List<EndingTable.Row> {
        val path = "ending[$index].when"
        if (row.rows.isEmpty()) problem(path, "Say when this ending comes")
        if (OTHERWISE in row.rows) {
            val alone = row.rows.size == ONE && index == endings.lastIndex
            if (!alone) problem(path, "'$OTHERWISE' stands alone in the last ending and takes what no other one takes")
            return emptyList()
        }
        return row.rows.mapIndexedNotNull { number, text ->
            val read = rows.read(text, book.at("$path[$number]"))
            problems.addAll(read.problemsOrEmpty())
            read.getOrNull()
        }
    }

    private fun rest(written: List<List<EndingTable.Row>>): List<EndingTable.Row> {
        val left = rows.otherwise(written.flatten()).take(MOST_ROWS + ONE).toList()
        val path = "ending[${endings.lastIndex}].when"
        if (left.isEmpty()) problem(path, "The endings above take every road, so this one never comes")
        if (left.size >
            MOST_ROWS
        ) {
            problem(path, "'$OTHERWISE' needs more than $MOST_ROWS rows here. Let fewer facts decide")
        }
        return left
    }

    private fun problem(
        path: String,
        message: String,
    ) {
        problems.add(invalid(book.at(path), message))
    }

    private companion object {
        const val MOST_ROWS = 256
        const val OTHERWISE = "otherwise"
    }
}
