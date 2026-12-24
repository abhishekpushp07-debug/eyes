package studio.apps.files.log

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.StoryClock

/** Selection uses original row numbers, including rows that are outside the rendered viewport. */
internal class LogViewer<T : Comparable<T>>(
    times: List<T>,
) {
    private val rows = times.toList()
    var first: Int? = null
        private set
    var second: Int? = null
        private set

    fun select(number: Int) {
        if (number !in FIRST..rows.size) {
            first = null
            second = null
            return
        }
        val prior = first
        if (prior != null && second == null && (prior == number.inc() || number == prior.inc())) {
            first = minOf(prior, number)
            second = maxOf(prior, number)
        } else {
            first = number
            second = null
        }
    }

    fun gap(): Pair<T, T>? {
        val from = rows[(first ?: return null).dec()]
        val to = rows[(second ?: return null).dec()]
        return minOf(from, to) to maxOf(from, to)
    }

    private companion object {
        const val FIRST = 1
    }
}

internal data class LogEntry(
    val time: StoryClock,
    val text: String,
    val columns: ImmutableList<String> = persistentListOf(),
    val matched: Boolean = false,
) {
    fun fields(): List<String> = listOf(time.format(), text) + columns
}

/** Search and the reader use the same cells, in the order the player sees them. */
internal class LogTable private constructor(
    val columns: ImmutableList<String>,
    val rows: ImmutableList<LogEntry>,
) {
    val lines: List<String> get() = rows.map { it.fields().joinToString(" ") }

    companion object {
        private val empty = LogTable(persistentListOf(), persistentListOf())

        fun read(record: JsonObject?): LogTable {
            if (record == null) return empty
            val entries = record["rows"] as? JsonArray ?: return empty
            val columns = record.labels("columns") ?: return empty
            val rows = entries.map { element -> (element as? JsonObject)?.row(columns.size) ?: return empty }
            return LogTable(columns, rows.toPersistentList())
        }

        private fun JsonObject.row(width: Int): LogEntry? {
            val time = (get("time") as? JsonPrimitive)?.content ?: return null
            val text = (get("text") as? JsonPrimitive)?.content ?: return null
            val cells = labels("cells")?.takeIf { it.size == width } ?: return null
            return LogEntry(StoryClock.parse(time).getOrNull() ?: return null, text, cells)
        }

        private fun JsonObject.labels(key: String): ImmutableList<String>? {
            val value = get(key) ?: return persistentListOf()
            if (value !is JsonArray) return null
            return value
                .map { cell ->
                    if (cell !is JsonPrimitive || !cell.isString || cell.content.isBlank()) return null
                    cell.content
                }.toPersistentList()
        }
    }
}
