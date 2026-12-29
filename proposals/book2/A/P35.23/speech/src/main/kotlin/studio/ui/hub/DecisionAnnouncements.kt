package studio.ui.hub

import studio.kernel.StoryInstant

/** Title writer only. Queue a ticket, then request one part immediately before each utterance. */
internal class DecisionAnnouncements(
    private val visit: DecisionVisit,
    private val time: (StoryInstant) -> String,
) {
    class Ticket internal constructor(internal val index: Int)

    private var pending: Ticket? = null
    private var part = 0
    private var reading = false

    fun count(): Int? = visit.rows()?.size

    fun queue(index: Int): Ticket? {
        // Every focus change invalidates old speech, even when the new target has disappeared.
        pending = null
        if (reading) return null
        val ticket = Ticket(index)
        pending = ticket
        var accepted = false
        try {
            val rows = visit.rows() ?: return null
            if (pending !== ticket || index !in rows.indices) return null
            part = 0
            accepted = true
            return ticket
        } finally {
            if (!accepted) cancel(ticket)
        }
    }

    fun cancel(ticket: Ticket): Boolean {
        if (ticket !== pending) return false
        pending = null
        return true
    }

    fun close() {
        pending = null
        visit.retire()
    }

    fun next(ticket: Ticket): String? {
        if (ticket !== pending || reading) return null
        reading = true
        var delivered = false
        try {
            val rows = visit.rows() ?: return null
            if (pending !== ticket) return null
            val row = rows[ticket.index]
            val text = when (part) {
                0 -> time(row.at).takeIf { it.isNotBlank() && visit.rows() === rows } ?: return null
                1 -> row.secondaryPrompt
                else -> row.primaryChoice
            }
            if (pending !== ticket) return null
            part++
            delivered = true
            return text
        } finally {
            if (!delivered || part == 3) pending = null
            reading = false
        }
    }
}
