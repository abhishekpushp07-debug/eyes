package studio.apps.chat.watch

import androidx.compose.runtime.Immutable
import studio.apps.chat.timeline.MessageRow
import studio.apps.chat.timeline.RevealedRows
import studio.engine.edit.editedAt
import studio.engine.edit.worded
import studio.engine.query.Timeline
import studio.engine.query.Watch
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

/** How a row stands on the watcher's page. */
internal enum class Sight {
    /** He had it before his eyes: it looks as it does in the chat. */
    READ,

    /** He never read it. */
    DIMMED,

    /** He never read it, and the player needs strong letters: the row keeps them and gets a thin line at its side. */
    LINED,
}

internal fun sight(
    read: Boolean,
    contrast: Boolean,
): Sight =
    when {
        read -> Sight.READ
        contrast -> Sight.LINED
        else -> Sight.DIMMED
    }

/** The conversation as it stood when the player opened the page. What comes in behind it does not move his place. */
@Immutable
internal class WatchedPage(
    /** The words of the story that gave the conversation away. */
    val line: String,
    val rows: RevealedRows,
    private val seen: Watch.Seen,
) {
    val thread: ThreadId get() = seen.thread

    fun row(fromTheEnd: Int): MessageRow = rows.row(rows.size.dec() - fromTheEnd)

    fun read(item: Item): Boolean = item.seq in seen
}

internal fun SessionState.gives(row: Item.Pill): Boolean = Watch.seen(this, row.seq) != null

internal fun SessionState.watched(
    pill: Int,
    line: String,
): WatchedPage? {
    val seen = Watch.seen(this, pill) ?: return null
    val here = OpContext.InThread(seen.thread)
    val rows = RevealedRows(Timeline(view.worded(here), null, null, null, null), edits = view.editedAt(here))
    return WatchedPage(line, rows, seen)
}
