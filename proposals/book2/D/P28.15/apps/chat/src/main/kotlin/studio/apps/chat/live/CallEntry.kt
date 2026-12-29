package studio.apps.chat.live

import studio.engine.query.Entry
import studio.engine.query.Kind
import studio.engine.session.CallSelector
import studio.engine.session.CallState
import studio.engine.session.ContactId

/** One retained serial owner per season. Only the trusted host selects or withdraws a conversation. */
internal class CallEntry(
    private val selected: CallSelector,
    private val describe: (Kind, Long) -> String,
    private val dispatch: (Request) -> Unit,
) {
    enum class Thread { Direct, Group, Service }
    data class Chat(val contact: ContactId, val kind: Thread, val callable: Boolean)
    sealed interface Waiting {
        data object None : Waiting
        data class Start(val occurrence: String, val contact: ContactId) : Waiting
    }
    sealed interface Request {
        data class CallStart(val act: Waiting.Start) : Request
        data class Unwritten(val contact: ContactId) : Request
        data class Log(val entry: Entry) : Request
    }

    private val visits = mutableSetOf<String>()
    private val spent = mutableSetOf<String>()
    private var current: Frame? = null

    fun withdraw() {
        current = null
    }

    fun select(visit: String, chat: Chat, waiting: Waiting?, restored: CallSelector): Frame? {
        withdraw()
        if (visit.isBlank() || !visits.add(visit) || chat.contact.isBlank() || waiting == null) return null
        if (waiting is Waiting.Start &&
            (waiting.contact.isBlank() || waiting.occurrence.isBlank() || waiting.occurrence in spent)) return null
        val rows = selected.callLog().entries
        if (waiting is Waiting.Start && rows.any { it.id == waiting.occurrence }) return null
        if (restored.callLog().entries != rows) return null
        return Frame(chat, waiting, restored, rows).also { current = it }
    }

    inner class Frame(
        private val chat: Chat,
        private val waiting: Waiting,
        private val restored: CallSelector,
        private val rows: List<Entry>,
    ) {
        private fun live() = current === this && selected.callLog().entries == rows && restored.callLog().entries == rows

        val hasButton get() = chat.kind == Thread.Direct && chat.callable && live()

        fun press() {
            if (!hasButton || selected.call != CallState.Idle || selected.recording != null ||
                restored.call != CallState.Idle || restored.recording != null) return
            val request = if (waiting is Waiting.Start && waiting.contact == chat.contact) {
                if (!spent.add(waiting.occurrence)) return
                Request.CallStart(waiting)
            } else Request.Unwritten(chat.contact)
            withdraw()
            dispatch(request)
        }

        private fun matches(row: Entry) = chat.kind == Thread.Direct && row.contact == chat.contact &&
            !row.staged && row in rows && live()

        fun pill(row: Entry): String? {
            if (!matches(row)) return null
            val text = describe(row.kind, row.count.toLong())
            return text.takeIf { it.isNotBlank() && matches(row) }
        }

        fun open(row: Entry) {
            if (pill(row) == null) return
            withdraw()
            dispatch(Request.Log(row))
        }
    }
}
