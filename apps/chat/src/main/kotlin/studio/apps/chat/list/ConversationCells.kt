package studio.apps.chat.list

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import studio.apps.chat.ChatPlugin
import studio.engine.query.ConversationRow
import studio.engine.query.selectors
import studio.engine.session.TitleSession
import studio.kernel.ThreadId
import studio.engine.director.Receipt as Delivery

/** One owner per mounted app. Reordering reuses cells, and a typing change only updates its preview. */
internal class ConversationCells(
    private val plugin: ChatPlugin,
    private val kinds: ThreadKinds,
) {
    private val active = mutableMapOf<ThreadId, Entry>()
    private val visible = mutableStateOf<List<ThreadCell>>(emptyList())
    val order: State<List<ThreadCell>> = visible

    suspend fun observe(session: TitleSession) {
        session.selectors.conversationRows.collect(::update)
    }

    fun update(rows: List<ConversationRow>) {
        val selected = rows.filter { it.row.id in plugin.threads }
        active.keys.retainAll(selected.mapTo(mutableSetOf()) { it.row.id })
        visible.value =
            selected.map { item ->
                val id = item.row.id
                val data = item.display()
                val entry = active.getOrPut(id) { Entry(data, item.row.typing) }
                entry.data.value = data
                entry.typing.value = item.row.typing
                entry.cell
            }
    }

    private fun ConversationRow.display(): ThreadRowData {
        val label = ThreadLabel(row.id, row.kind, row.title, avatar)
        val ticks =
            when (previewReceipt) {
                Delivery.SENT -> Receipt.SENT
                Delivery.DELIVERED -> Receipt.DELIVERED
                Delivery.READ -> Receipt.READ
                null -> null
            }
        return kinds.decorate(ThreadRowData(label, row.preview, time, row.unread, ticks), sender)
    }

    private class Entry(
        initial: ThreadRowData,
        dots: Boolean,
    ) {
        val data = mutableStateOf(initial)
        val typing = mutableStateOf(dots)
        val cell = ThreadCell(initial.label.id, data, typing)
    }
}
