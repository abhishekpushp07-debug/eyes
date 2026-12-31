package studio.engine.sitting

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.paper.WrittenPaper
import studio.engine.paper.papers
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.laid
import studio.engine.vm.messageRow
import studio.kernel.ContactId
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target

/** Where the sitting stands, for one session. A frame that shows nothing new gives the very same view again. */
public class SittingReader(
    internal val session: TitleSession,
) {
    @Volatile
    private var last: Shown? = null

    public fun view(frame: SessionState): SittingView? = read(frame)?.view

    /** What he left on his table for [question] with `Intent.Lay`, also when the app was closed since. A message comes without its words. */
    public fun laid(
        frame: SessionState,
        question: Int,
    ): PersistentList<Target> =
        frame
            .laid(question)
            .map { thing -> thing.messageRow()?.let { (chat, row) -> Target.Message(chat, "", row) } ?: thing }
            .toPersistentList()

    internal fun read(frame: SessionState): SittingReading? = shown(frame)?.sitting

    /** All papers of this episode, as they stand at this frame. */
    internal fun papers(frame: SessionState): PersistentList<WrittenPaper> = shown(frame)?.papers ?: persistentListOf()

    private fun shown(frame: SessionState): Shown? {
        val pack = frame.view.pack ?: return null
        val before = last?.takeIf { it.book.pack === pack }
        // A paused or locked screen has no directory, and he still knows what his papers are called.
        val files = session.knownFiles(frame)?.visible ?: session.filesAt(frame.view)
        val beats = frame.freshBeats()
        val same = before != null && before.frame.view === frame.view && before.beats == beats && before.files == files
        return if (same) {
            before
        } else {
            Shown(before?.book ?: SittingBook(pack, session.language), frame, beats, files).also {
                last =
                    it
            }
        }
    }

    /** Nothing is read before somebody asks for it. */
    private class Shown(
        val book: SittingBook,
        val frame: SessionState,
        val beats: List<String>,
        val files: FileDirectory?,
    ) {
        val sitting by lazy { book.open(frame, files) }
        val papers by lazy { frame.papers(book, files) }
    }

    /** What becomes of a paper he lays before the bench. Only what was [Sent] is in the journal. */
    public sealed interface Tender {
        public data object Sent : Tender

        public data class Refused(
            val verdict: ChainVerdict,
        ) : Tender

        public data class OutOfTurn(
            val floor: ContactId,
        ) : Tender

        /** It answers nothing, and the bench says "Go on". The screen counts these as on the cross board. */
        public data object Unmoved : Tender

        /** The room had moved on. Nothing happened, nothing counts, he may press again. */
        public data object Late : Tender

        /** He does not hold the thing, or not any more: its message was changed or taken down meanwhile. Nothing counts. */
        public data object Gone : Tender
    }

    /** Whether proofs can carry a claim, and if not, the reason the bench gives. */
    public sealed interface ChainVerdict {
        public data object Stands : ChainVerdict

        /** Two proofs, by their places in the row, that are one [voice] speaking twice. Without a name it is only one hand. */
        public data class SameVoice(
            val first: Int,
            val second: Int,
            val voice: String? = null,
        ) : ChainVerdict

        /** Every proof has its own voice, but [missing] more are needed. */
        public data class TooFew(
            val missing: Int,
        ) : ChainVerdict

        public companion object {
            /** A repeated voice is named before a missing proof: that is the mistake the player can see on his own table. */
            public fun of(
                voices: List<String>,
                needed: Int,
            ): ChainVerdict {
                val first = mutableMapOf<String, Int>()
                for ((place, voice) in voices.withIndex()) {
                    first.put(voice, place)?.let { return SameVoice(it, place) }
                }
                return if (voices.size < needed) TooFew(needed - voices.size) else Stands
            }
        }
    }
}

/** Beats fall while the row they belong to is still on its way. */
private fun SessionState.freshBeats(): List<String> =
    beatsOnScreen(OpContext.InScene) +
        director.threadBeats?.let { beatsOnScreen(OpContext.InThread(it.thread)) }.orEmpty()
