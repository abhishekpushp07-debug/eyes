package studio.apps.chat.list

import studio.apps.chat.ChatHost
import studio.apps.chat.RouteHost
import studio.apps.chat.earlierEpisodes
import studio.apps.chat.earlierText
import studio.apps.chat.hasEarlierEpisodes
import studio.engine.phone.Phones
import studio.engine.query.ConversationRow
import studio.engine.query.ThreadRow
import studio.engine.session.HistoryItem
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext

private const val READ = 0
private val lineBreaks = Regex("[\\r\\n\\u0085\\u2028\\u2029]+")

/** Keep active threads in selector order, then the most recent historical activity, then empty seeds. */
internal class EarlierPreviews(
    private val past: Map<ThreadId, ConversationRow>,
    private val host: ChatHost,
) {
    fun merge(rows: List<ConversationRow>): List<ConversationRow> {
        if (past.isEmpty()) return rows
        val (active, seeds) = rows.partition(::live)
        val shown = active.mapTo(mutableSetOf()) { it.row.id }
        val typing = seeds.filter { it.row.typing }.mapTo(mutableSetOf()) { it.row.id }
        return buildList {
            for (entry in active) {
                val previous = past[entry.row.id]
                add(if (previous == null || entry.row.preview.isNotEmpty()) entry else previous.withActivity(entry))
            }
            for ((id, entry) in past) {
                if (id !in shown &&
                    host.holds(id)
                ) {
                    add(if (id in typing) entry.copy(row = entry.row.copy(typing = true)) else entry)
                }
            }
            addAll(seeds.filterNot { it.row.id in past })
        }
    }

    private fun live(entry: ConversationRow): Boolean {
        val row = entry.row
        if (row.id !in past && host.title.seeds == null) {
            return row.at != null || row.preview.isNotEmpty() || row.unread > READ
        }
        val last =
            host.session
                .currentConversation(row.id)
                .timeline.items
                .lastOrNull()
        return (last?.seq ?: READ) > READ
    }

    private fun ConversationRow.withActivity(current: ConversationRow): ConversationRow =
        copy(row = current.row.copy(preview = row.preview), time = current.time.ifBlank { time })
}

/** The finished episodes know every phone. Only what lies on the one in hand stands in its list. */
private fun ChatHost.holds(chat: ThreadId): Boolean {
    val frame =
        (this as? RouteHost)
            ?.playback
            ?.session
            ?.state
            ?.value ?: return true
    return Phones.holds(frame, OpContext.InThread(chat))
}

internal suspend fun ChatHost.earlierPreviews(threads: Set<ThreadId>): EarlierPreviews {
    val playback = (this as? RouteHost)?.playback
    if (playback?.hasEarlierEpisodes != true) return EarlierPreviews(emptyMap(), this)
    val earlier =
        title.cast.threads.mapNotNull { thread ->
            if (thread.id !in threads) return@mapNotNull null
            val rows = playback.earlierEpisodes(thread.id)
            val latest = rows.lastOrNull() ?: return@mapNotNull null
            latest.seq to preview(thread, rows)
        }
    return EarlierPreviews(earlier.sortedByDescending { it.first }.associate { it.second.row.id to it.second }, this)
}

private fun ChatHost.preview(
    thread: ThreadDef,
    rows: List<HistoryItem>,
): ConversationRow {
    val contacts = title.cast.contacts
    val player = contacts.firstOrNull { it.kind == ContactKind.ME }?.id
    val peer = thread.members.firstOrNull { it != player }
    val avatar =
        contacts
            .firstOrNull { it.id == peer && it.kind != ContactKind.UNKNOWN_NUMBER }
            ?.avatar
            ?.takeUnless { thread.kind == ThreadKind.GROUP || thread.kind == ThreadKind.UNKNOWN_NUMBER }
    val at = rows.asReversed().firstNotNullOfOrNull { it.item.at }
    val item = rows.asReversed().firstNotNullOfOrNull { previewText(it.item)?.let { text -> it.item to text } }
    val from = (item?.first as? Item.Bubble)?.from
    val sender = contacts.firstOrNull { it.id == from && it.kind != ContactKind.UNKNOWN_NUMBER }?.name
    val preview = lineBreaks.replace(item?.second.orEmpty(), " ")
    val row = ThreadRow(thread.id, thread.title, thread.kind, preview, READ, at, typing = false, receipt = null)
    val mine = from != null && from == player
    return ConversationRow(row, avatar, at?.date?.format().orEmpty(), mine, null, sender, null)
}

private fun ChatHost.previewText(item: Item): String? =
    when (item) {
        is Item.Bubble -> {
            item.body.earlierText(lex)
        }

        is Item.Deleted -> {
            lex.text(LexKeys.CHAT_DELETED)
        }

        is Item.Pill -> {
            val event = item.event.takeUnless { it.kind == "draft.deleted" }
            event?.fields?.let { it["label"] ?: it["text"] }
        }

        else -> {
            null
        }
    }
