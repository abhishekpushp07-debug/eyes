package studio.engine.sitting

import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.OpContext

/** Where the sitting stands, for one session. A frame that shows nothing new gives the very same view again. */
public class SittingReader internal constructor(
    internal val session: TitleSession,
    private val answers: SessionState.(question: Int) -> List<Answered>,
) {
    /** The machine does not keep its list of answers yet. Until then the record has what was said, and no marks. */
    public constructor(session: TitleSession) : this(session, { emptyList() })

    @Volatile
    private var last: Shown? = null

    public fun view(frame: SessionState): SittingView? = read(frame)?.view

    internal fun read(frame: SessionState): SittingReading? {
        val pack = frame.view.pack ?: return null
        val before = last?.takeIf { it.book.pack === pack }
        // A paused or locked screen has no directory. The names on the papers stay what they were.
        val files = session.revealedFiles(frame) ?: before?.files
        val beats = frame.freshBeats()
        if (before != null && before.world === frame.view && before.beats == beats &&
            before.files == files
        ) {
            return before.sitting
        }
        val book = before?.book ?: SittingBook(pack)
        val sitting = book.open(frame, files) { frame.answers(it) }
        return Shown(book, frame.view, beats, files, sitting).also { last = it }.sitting
    }

    private class Shown(
        val book: SittingBook,
        val world: RevealedWorld,
        val beats: List<String>,
        val files: FileDirectory?,
        val sitting: SittingReading?,
    )
}

/** Beats fall while the row they belong to is still on its way. */
private fun SessionState.freshBeats(): List<String> =
    beatsOnScreen(OpContext.InScene) +
        director.threadBeats?.let { beatsOnScreen(OpContext.InThread(it.thread)) }.orEmpty()
