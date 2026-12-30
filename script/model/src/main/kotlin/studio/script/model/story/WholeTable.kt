package studio.script.model.story

import kotlinx.serialization.KSerializer
import studio.kernel.StoryInstant
import studio.script.model.SnapshotSerializer

/**
 * What is wrong with one row, said to the writer in the keys of the file and with what to write instead.
 * [table] and [row], counted from zero, lead the compiler to the line. Below zero: no single row.
 */
public data class RowFault(
    val table: String,
    val row: Int,
    val text: String,
)

/**
 * A table is taken whole or not at all. One bad row would otherwise go missing in silence, and the player would
 * search for a thing that is not there. For [picture] see [StoryTable].
 */
internal fun <T : Any> wholeTable(
    name: String,
    rows: KSerializer<T>,
    faults: (T) -> List<RowFault>,
    picture: Boolean = false,
): StoryTable<T> {
    val whole = SnapshotSerializer(rows) { table -> table.also { require(faults(it).isEmpty()) } }
    return StoryTable(name, whole, picture)
}

internal fun <T> List<T>.faults(
    table: String,
    fault: (T) -> String?,
): List<RowFault> = mapIndexedNotNull { row, value -> fault(value)?.let { RowFault(table, row, it) } }

/** Two rows for one thing are a contradiction, never a merge. The later row is the one at fault. */
internal fun <T, K> List<T>.repeated(
    table: String,
    key: (T) -> K,
    text: (T) -> String,
): List<RowFault> {
    val seen = mutableSetOf<K>()
    return faults(table) { row -> text(row).takeIf { !seen.add(key(row)) } }
}

internal fun StoryInstant.spoken(): String = "$date $clock"

/** Story minutes of a visit. Looks spend them, so every player gets the same. A month in a stranger's phone is no visit. */
internal val VISIT: IntRange = SHORTEST_VISIT..LONGEST_VISIT

private const val SHORTEST_VISIT = 1
private const val LONGEST_VISIT = 1_440

internal fun String.isLine(): Boolean = isNotBlank() && none(Char::isISOControl)
