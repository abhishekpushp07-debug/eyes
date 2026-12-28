package studio.engine.session

import java.util.Collections

/** P35.04 proposal. Record the codec's byte ranges in one uncompressed buffer, including all framing. */
internal object SeasonBudget {
    const val RESULT_LIMIT = 6 * 1024
    const val SAVE_LIMIT = 48 * 1024

    // Absolute offsets in the same buffer. Empty deltas use start until start.
    data class Result(
        val whole: IntRange,
        val carryDelta: IntRange,
        val facts: IntRange,
        val replayRecord: IntRange,
        val statistics: IntRange,
    )

    class Measure internal constructor(
        val bytes: Int,
        val limit: Int,
        parts: Map<String, Int>,
        finished: List<Measure> = emptyList(),
    ) {
        val parts: Map<String, Int> = Collections.unmodifiableMap(parts.toMap())
        val finished: List<Measure> = Collections.unmodifiableList(finished.toList())

        /** Compare against a previous measurement of the same route, when available. */
        fun violations(previous: Measure? = null): List<String> = buildList {
            require(previous == null || previous.limit == limit)
            fun check(name: String, now: Measure, before: Measure?) {
                if (now.bytes < now.limit) return
                val sizes = now.parts.entries.joinToString { (key, size) ->
                    val growth = before?.parts?.get(key)?.let { size - it } ?: 0
                    "$key=$size" + if (growth > 0) " (+$growth)" else ""
                }
                add("$name requires < ${now.limit} bytes, got ${now.bytes} [$sizes]")
            }
            finished.forEachIndexed { i, result ->
                check("episode ${i + 1}", result, previous?.finished?.get(i))
            }
            check(if (limit == RESULT_LIMIT) "episode" else "save", this@Measure, previous)
        }
    }

    fun episode(encoded: ByteArray, fields: Result): Measure {
        require(fields.whole == encoded.indices)
        return measureResult(fields)
    }

    /** The checkpoint immediately before the sixth result is committed. */
    fun save(
        encoded: ByteArray,
        metadata: IntRange,
        seasonState: IntRange,
        finished: List<Result>,
        inProgress: IntRange,
    ): Measure {
        val records = finished.toList()
        require(records.size == 5 && !inProgress.isEmpty())
        val sections = linkedMapOf("metadata" to metadata, "seasonState" to seasonState)
        records.forEachIndexed { index, result -> sections["episode ${index + 1}"] = result.whole }
        sections["inProgress"] = inProgress
        return Measure(encoded.size, SAVE_LIMIT, sizes(encoded.indices, sections), records.map(::measureResult))
    }

    private fun measureResult(r: Result) = Measure(
        r.whole.bytes, RESULT_LIMIT,
        sizes(
            r.whole,
            linkedMapOf(
                "carryDelta" to r.carryDelta, "facts" to r.facts,
                "replayRecord" to r.replayRecord, "statistics" to r.statistics,
            ),
        ),
    )

    private val IntRange.bytes get() = last - first + 1

    private fun sizes(whole: IntRange, sections: Map<String, IntRange>): Map<String, Int> {
        require(!whole.isEmpty())
        var next = whole.first
        val sizes = linkedMapOf<String, Int>()
        var framing = whole.bytes
        for ((name, span) in sections.entries.sortedBy { it.value.first }) {
            require(span.first >= whole.first && span.last <= whole.last && span.last >= span.first - 1)
            if (!span.isEmpty()) {
                require(span.first >= next)
                next = span.last + 1
            }
            sizes[name] = span.bytes
            framing -= span.bytes
        }
        sizes["framing"] = framing
        return sizes
    }

    /** Per-load, single-writer cache. A failed rebuild must not publish a history. */
    class Loaded<M, S, T : Any, H : Any>(
        decodeMetadata: () -> M,
        decodeSeason: () -> S,
        private val rebuild: (S, T) -> H,
    ) {
        val metadata = decodeMetadata()
        val season = decodeSeason()
        private val histories = mutableMapOf<T, H>()

        fun open(thread: T): H = histories.getOrPut(thread) { rebuild(season, thread) }
    }
}
