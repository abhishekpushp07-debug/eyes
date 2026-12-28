package studio.engine.query

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId

/** Fold only the director's revealed items. Persist the settled rows, never the one-emission arrival. */
internal class ThreadBirth private constructor(
    private val last: Reveal?,
    val rows: List<Row>,
) {
    data class Position(
        val episode: Int,
        val seq: Int,
    ) : Comparable<Position> {
        override fun compareTo(other: Position): Int =
            if (episode == other.episode) seq.compareTo(other.seq) else episode.compareTo(other.episode)
    }

    /**
     * A private item belongs to its resolved destination, even when announced from a group.
     * A reveal with neither thread advances the sequence without touching a conversation.
     */
    data class Reveal(
        val at: Position,
        val context: ThreadId? = null,
        val privateThread: ThreadId? = null,
    ) {
        val destination: ThreadId? get() = privateThread ?: context
    }

    data class Row(
        val id: ThreadId,
        val born: Position,
        val latest: Position,
        val fresh: Boolean = false,
    )

    data class NoticeRoute(
        val thread: ThreadId,
        val anchor: Position,
    )

    data class Emission(
        val next: ThreadBirth,
        val rows: List<Row>,
        val notice: NoticeRoute?,
    )

    /** Commit next before delivering the emission. An identical redelivery at the cursor emits nothing. */
    fun reveal(item: Reveal): Outcome<Emission?> {
        if (item == last) return Outcome.Ok(null)
        if (item.at.episode <= 0 || item.at.seq < 0 || (last != null && item.at <= last.at)) {
            return invalid()
        }
        val id = item.destination
        if (id == null) return Outcome.Ok(Emission(ThreadBirth(item, rows), rows, null))

        val previous = rows.firstOrNull { it.id == id }
        val latest = Row(id, previous?.born ?: item.at, item.at)
        val settled = buildList {
            add(latest)
            for (row in rows) if (row.id != id) add(row)
        }
        val arrival = if (previous == null) {
            buildList {
                add(latest.copy(fresh = true))
                addAll(rows)
            }
        } else {
            settled
        }
        val notice = item.privateThread?.let { NoticeRoute(it, item.at) }
        return Outcome.Ok(Emission(ThreadBirth(item, settled), arrival, notice))
    }

    companion object {
        /** Earlier episodes and an already revealed prefix can arrive grouped by thread, including negative seed rows. */
        fun resume(history: Iterable<Reveal> = emptyList()): Outcome<ThreadBirth> {
            val seen = mutableSetOf<Position>()
            val byThread = mutableMapOf<ThreadId, Row>()
            var last: Reveal? = null
            for (item in history) {
                if (item.at.episode <= 0 || !seen.add(item.at)) return invalid()
                if (last == null || item.at > last.at) last = item
                val id = item.destination ?: continue
                val old = byThread[id]
                byThread[id] = if (old == null) {
                    Row(id, item.at, item.at)
                } else {
                    Row(id, minOf(old.born, item.at), maxOf(old.latest, item.at))
                }
            }
            val rows = buildList { addAll(byThread.values.sortedByDescending { it.latest }) }
            return Outcome.Ok(ThreadBirth(last, rows))
        }

        private fun invalid(): Outcome.Err =
            Outcome.Err(listOf(Problem(ProblemCode.ENGINE_INVARIANT, Severity.ERROR, "Invalid reveal order")))
    }
}
