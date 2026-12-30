package studio.apps.files.log

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonObject
import studio.kernel.StoryClock
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileOrigin
import studio.script.model.story.RecordKind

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

/** StoryClock is a value class around one Int. Every displayed cell belongs to a frozen list. */
@Immutable
internal data class LogEntry(
    val time: StoryClock,
    val text: String,
    val columns: ImmutableList<String> = persistentListOf(),
    val matched: Boolean = false,
) {
    fun fields(): ImmutableList<String> = persistentListOf(time.format(), text).addingAll(columns)
}

/** Search and the reader use the same cells, in the order the player sees them. */
internal class LogTable private constructor(
    val columns: ImmutableList<String>,
    val rows: ImmutableList<LogEntry>,
    /** Null: the plain table. */
    val kind: RecordKind? = null,
) {
    val lines: List<String> get() = rows.map { it.fields().joinToString(" ") }

    companion object {
        private val empty = LogTable(persistentListOf(), persistentListOf())

        /** An episode carries only its own registers. One of an earlier episode has no rows here. */
        fun of(
            pack: EpisodePack,
            source: FileContent.Log,
        ): LogTable = read(record(pack, source))

        /** What the binding says of a log of this episode. A log of an earlier one lies in that one's pack. */
        fun record(
            pack: EpisodePack,
            source: FileContent.Log,
        ): JsonObject? {
            val here = FileOrigin(pack.header.season, pack.header.episode)
            return if (source.origin == here) pack.direction["log.${source.id}"] else null
        }

        fun read(record: JsonObject?): LogTable {
            val table = FileContent.Log.Table.read(record) ?: return empty
            val rows = table.rows.map { LogEntry(it.time, it.text, it.cells.toPersistentList()) }
            return LogTable(table.columns.toPersistentList(), rows.toPersistentList(), RecordKind.of(record))
        }
    }
}
