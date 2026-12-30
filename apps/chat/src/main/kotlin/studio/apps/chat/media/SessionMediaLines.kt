package studio.apps.chat.media

import studio.engine.edit.worded
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ir.OpContext

/** An old quote can outlive a restart. Require the displayed item itself in the revealed prefix. */
internal fun SessionState.mediaLines(
    thread: ThreadId,
    item: Item,
    cast: Cast,
    words: Lexicon,
): MediaLines? {
    if (status != SessionStatus.PLAYING || director.locked || director.gate != null) return null
    if (director.revealed != view.revealed) return null
    val prefix = view.worded(OpContext.InThread(thread))
    val position = prefix.binarySearchBy(item.seq) { it.seq }
    if (prefix.getOrNull(position) !== item) return null
    return MediaLines(view, cast, words)
}
