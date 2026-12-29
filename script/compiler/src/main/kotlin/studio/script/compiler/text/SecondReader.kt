package studio.script.compiler.text

import studio.kernel.Hash

/** Somebody's yes to one line as it stood then. [reader] is a mark of two letters and never a name. */
public data class Reading(
    val key: String,
    val print: String,
    val reader: String,
)

public enum class ReadState { OPEN, CHANGED, READ }

/**
 * Who has read which line of a translation on a phone. A yes holds the fingerprint of both texts, so a changed word opens
 * its own line again and no other. Whoever translated the lines is no second reader of them.
 */
public class SecondReader(
    private val translator: String,
    readings: Collection<Reading>,
) {
    private val byKey = readings.filter { it.reader != translator }.groupBy { it.key }

    public fun state(line: TwinLine): ReadState {
        val own = byKey[line.key].orEmpty()
        return when {
            own.isEmpty() -> ReadState.OPEN
            own.any { it.print == print(line) } -> ReadState.READ
            else -> ReadState.CHANGED
        }
    }

    public companion object {
        private const val SHORT = 16
        private const val FIELDS = 3
        private const val SPLIT = '\t'
        private val mark = Regex("[a-z]{2}")

        /** Null for a mark that could be a name. */
        public fun read(
            line: TwinLine,
            reader: String,
        ): Reading? = if (mark.matches(reader)) Reading(line.key, print(line), reader) else null

        /** One yes a line: key, fingerprint, mark. Sorted, so that two people's work merges. */
        public fun write(readings: Collection<Reading>): String =
            readings
                .map { listOf(it.key, it.print, it.reader).joinToString("$SPLIT") }
                .toSortedSet()
                .joinToString("") { "$it\n" }

        /** Lines nobody can read count as not read. */
        public fun parse(text: String): List<Reading> =
            text.lines().mapNotNull { row ->
                val parts = row.trimEnd('\r').split(SPLIT)
                if (parts.size != FIELDS || !mark.matches(parts.last())) return@mapNotNull null
                val (key, print, reader) = parts
                Reading(key, print, reader)
            }

        private fun print(line: TwinLine): String =
            Hash.sha256("${line.source}\u0000${line.target}".encodeToByteArray()).hex.take(SHORT)
    }
}
