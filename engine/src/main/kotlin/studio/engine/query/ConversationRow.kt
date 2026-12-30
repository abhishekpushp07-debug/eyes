package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.director.Receipt
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext

/** The underlying row retains the latest sent receipt. Only a player preview can draw ticks beside its text. */
@Suppress("LongParameterList")
public data class ConversationRow(
    val row: ThreadRow,
    val avatar: AssetId?,
    val time: String,
    val fromPlayer: Boolean,
    val previewReceipt: Receipt?,
    val sender: String?,
    val glyph: String?,
    /** So many of the unread messages were opened on another device of the player's account. */
    val opened: Int = 0,
    /** The story goes on here and nothing new is to be read: a mark without a number. */
    val waits: Boolean = false,
)

internal fun Flow<SessionState>.conversationRows(): Flow<PersistentList<ConversationRow>> {
    val incoming = IncomingCursor()
    return distinctUntilChanged { previous, next ->
        previous.view === next.view && previous.playback == next.playback && previous.readThrough == next.readThrough &&
            previous.director.notices == next.director.notices &&
            previous.director.visibleTyping == next.director.visibleTyping &&
            previous.director.receipts == next.director.receipts
    }.map { state ->
        state.conversations(incoming.advance(state.view, state.playback))
    }.distinctUntilChanged()
}

private fun SessionState.conversations(incoming: IncomingIds): PersistentList<ConversationRow> {
    val marks = readThrough.mapValues { it.value.toLong() }
    val words by lazy { Lexicon.layered(Lexicons.defaults, Lexicon(view.raw.lexicon)) }
    val rows =
        view.threadRows(null, director, marks, incoming) { thread, item ->
            if (item is Item.Bubble && item.body is Body.Text) null else view.mediaPreview(thread, item, words)
        }
    return rows.map { entry -> conversation(entry) }.toPersistentList()
}

private fun SessionState.conversation(entry: ThreadRowData): ConversationRow {
    val items = view.items(OpContext.InThread(entry.id))
    val sent = items.lastOrNull { it is Item.Bubble && it.from == view.raw.player }
    val activity = entry.activity
    val preview = activity.preview
    val row =
        ThreadRow(
            entry.id,
            entry.thread.title,
            entry.thread.kind,
            preview?.text.orEmpty(),
            activity.unread,
            entry.at,
            activity.typing,
            // What stood on the phone before the story began was read long ago.
            sent?.let { if (it.seq < FIRST_REVEAL) Receipt.READ else Watch.receipt(this, entry.id, it.seq) },
        )
    val mine = preview?.fromPlayer == true
    val receipt = row.receipt.takeIf { mine }
    val opened = Watch.openedElsewhere(this, entry.id)
    return ConversationRow(
        row,
        entry.avatar,
        activity.time,
        mine,
        receipt,
        preview?.sender,
        preview?.glyph,
        opened,
        waitsIn(entry.id),
    )
}

private const val FIRST_REVEAL = 0
