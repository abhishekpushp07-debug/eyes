package studio.engine.query

import studio.engine.director.Notice
import studio.engine.director.NoticeKind
import studio.engine.query.ThreadBirth.Reveal
import studio.engine.query.ThreadBirth.Row
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.ir.OpContext

/** Single writer. Save only revealed positions and ids, never previews or transient arrival flags. */
internal class ThreadDelivery private constructor(private var state: ThreadBirth) {
    private var busy = false
    val rows: List<Row> get() = state.rows

    /** The director supplies the prepared notice only for a resolved private message. */
    fun dispatch(
        item: Reveal,
        message: Notice?,
        save: (List<Reveal>) -> Boolean,
        publish: (List<Row>, Notice?) -> Unit,
    ): Outcome<Boolean> {
        if (busy) return invalid("Nested thread delivery")
        if ((item.privateThread == null) != (message == null)) return invalid("Missing or unexpected private notice")
        if (message != null) {
            val from = (message.context as? OpContext.InThread)?.id
            if (from == null || (from != item.context && from != item.privateThread) ||
                message.seq != item.at.seq || message.kind !in messageKinds
            ) return invalid("Mismatched private notice")
        }

        return state.reveal(item).flatMap { emission ->
            if (emission == null) return@flatMap Outcome.Ok(false)
            val notice = emission.notice?.let {
                message?.copy(context = OpContext.InThread(it.thread), kind = NoticeKind.MESSAGE)
            }
            busy = true
            try {
                if (!save(emission.next.checkpoint(item))) return@flatMap invalid("Thread checkpoint rejected")
                state = emission.next
                publish(emission.rows, notice)
                Outcome.Ok(true)
            } finally {
                busy = false
            }
        }
    }

    // Keep both endpoints for each thread and the exact cursor, even when it has no conversation.
    private fun ThreadBirth.checkpoint(cursor: Reveal): List<Reveal> = buildList {
        for (row in rows) {
            if (row.born != cursor.at) add(Reveal(row.born, row.id))
            if (row.latest != row.born && row.latest != cursor.at) add(Reveal(row.latest, row.id))
        }
        add(cursor)
    }

    companion object {
        private val messageKinds = setOf(NoticeKind.MESSAGE, NoticeKind.GROUP, NoticeKind.SYSTEM)

        fun resume(history: Iterable<Reveal> = emptyList()): Outcome<ThreadDelivery> =
            ThreadBirth.resume(history).map(::ThreadDelivery)

        private fun invalid(reason: String) =
            Outcome.Err(listOf(Problem(ProblemCode.ENGINE_INVARIANT, Severity.ERROR, reason)))
    }
}
