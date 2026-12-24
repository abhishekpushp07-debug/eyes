package studio.apps.chat.media

import studio.engine.query.Timeline
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ir.OpContext

/** The two flows can publish in either order during restart. Wait for the exact displayed timeline. */
internal fun SessionState.mediaLines(
    thread: ThreadId,
    timeline: Timeline,
    cast: Cast,
    words: Lexicon,
): MediaLines? {
    if (status != SessionStatus.PLAYING || director.locked || director.gate != null) return null
    if (director.revealed != view.revealed) return null
    val prefix = view.items(OpContext.InThread(thread))
    if (prefix.isEmpty() || prefix.size != timeline.items.size || prefix.last() !== timeline.items.last()) return null
    return MediaLines(view, cast, words)
}
