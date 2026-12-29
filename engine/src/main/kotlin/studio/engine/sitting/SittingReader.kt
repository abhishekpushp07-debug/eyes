package studio.engine.sitting

import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.OpContext

/** Where the sitting stands, for one session. A frame that shows nothing new gives the very same view again. */
public class SittingReader(
    private val session: TitleSession,
) {
    @Volatile
    private var last: Reading? = null

    public fun view(frame: SessionState): SittingView? {
        val pack = frame.view.pack ?: return null
        val before = last?.takeIf { it.book.pack === pack }
        val beats = frame.freshBeats()
        if (before != null && before.shown === frame.view && before.beats == beats) return before.sitting
        val book = before?.book ?: SittingBook(pack)
        return Reading(book, frame.view, beats, book.view(frame)).also { last = it }.sitting
    }

    private class Reading(
        val book: SittingBook,
        val shown: RevealedWorld,
        val beats: List<String>,
        val sitting: SittingView?,
    )
}

/** Beats fall while the row they belong to is still on its way. */
private fun SessionState.freshBeats(): List<String> =
    beatsOnScreen(OpContext.InScene) +
        director.threadBeats?.let { beatsOnScreen(OpContext.InThread(it.thread)) }.orEmpty()
