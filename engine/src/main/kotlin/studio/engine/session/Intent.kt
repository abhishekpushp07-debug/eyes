package studio.engine.session

import kotlinx.collections.immutable.PersistentList
import kotlinx.coroutines.CompletableDeferred
import studio.engine.director.Notice
import studio.engine.director.Pace
import studio.engine.paper.Composition
import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Target
import studio.script.model.story.Order

public sealed interface Intent {
    public data class Play(
        val input: Input,
    ) : Intent

    /** Dismiss a passive app or reminder row for this playback only. */
    public data class DismissNotice(
        val playback: Long,
        val seq: Int,
    ) : Intent

    public data class Focus(
        val ctx: Ctx?,
    ) : Intent

    /** Highest revealed row that actually completed its on-screen dwell. */
    public data class Read(
        val thread: ThreadId,
        val through: Int,
        val playback: Long,
    ) : Intent

    /** One thing opened on the phone in hand, a wrong code included. It is what the player saw, never a story action. */
    public data class Look(
        val playback: Long,
        val target: Target,
    ) : Intent

    /**
     * His finger lies on the last lines of an evening, or a voice still says them: their time begins anew, and [slowly] it is
     * twice as long. At any other moment it changes nothing.
     */
    public data class ReadOn(
        val slowly: Boolean,
    ) : Intent

    /** One post, story or reel was opened. It only looks different from then on, never a story action. */
    public data class Watch(
        val playback: Long,
        val id: String,
    ) : Intent

    /** Mark just one demonstrated tool, keeping newer navigation and read marks intact. */
    public data class CoachSeen(
        val playback: Long,
        val interaction: Int,
        val kind: String,
    ) : Intent

    /**
     * What he has decided so far in a scene outside. It lies in the save, so whoever closes the app comes back to it.
     * [given] makes it final: only then it can be watched, and no other plan replaces it.
     */
    public data class KeepOrder(
        val playback: Long,
        val order: Order,
        val given: Boolean = false,
    ) : Intent

    /** What he calls a line he kept. His own word for it, never a story action. */
    public data class NamePin(
        val pin: PinId,
        val name: String,
    ) : Intent

    /** A length he measured in a room, by its name in `Places.evidence`: he keeps it or lets it go. Never a story action. */
    public data class KeepLength(
        val name: PinId,
        val kept: Boolean,
    ) : Intent

    /**
     * All that lies on the table of an open [question] now, in its order, after every touch. The story does not hear
     * it. [Nothing][studio.script.model.ir.Nothing] keeps a place empty.
     */
    public data class Lay(
        val playback: Long,
        val question: Int,
        val things: PersistentList<Target>,
    ) : Intent

    /** Words and the selected blank are view state, never a story action. */
    public data class EditPage(
        val playback: Long,
        val draft: ViewState.Draft,
    ) : Intent

    /** A page he is composing, after every touch. Like [EditPage] it is what he sees and never a story action. */
    public data class Write(
        val playback: Long,
        val ask: Int,
        val page: Composition,
    ) : Intent

    /** A settled message anchor. A null anchor means that this conversation reached the bottom. */
    public data class Scroll(
        val thread: ThreadId,
        val anchor: ScrollAnchor?,
        val playback: Long,
        val rowHeight: Int,
    ) : Intent

    /** Update only navigation. A dwell mark or scroll change may already be ahead in the mailbox. */
    public data class Route(
        val route: String,
        val thread: ThreadId?,
        val playback: Long,
    ) : Intent

    public data class Unlock(
        val notice: Notice? = null,
    ) : Intent

    /** A page of the player lies over the whole phone, or no longer. The story goes on, but no question runs out unseen. */
    public data class Covered(
        val on: Boolean,
    ) : Intent

    public data object Hurry : Intent

    public data class SetPace(
        val pace: Pace,
    ) : Intent

    public data object Pause : Intent

    public data object Resume : Intent

    public data object ClearGate : Intent

    public data class StartEpisode(
        val n: Int,
    ) : Intent

    public data class View(
        val state: ViewState,
    ) : Intent {
        public companion object {
            /** Existing mounted controls submit a dwell mark, never a replacement navigation snapshot. */
            public operator fun invoke(
                thread: ThreadId,
                through: Int,
                playback: Long,
            ): Read = Read(thread, through, playback)
        }
    }

    public data object AcknowledgeNotice : Intent

    public data class DismissRecap(
        val playback: Long,
    ) : Intent

    public data object RetryStep : Intent

    public sealed interface Slot : Intent

    public data object RestartEpisode : Slot

    public data class ResetTitle(
        val confirmed: Boolean,
    ) : Slot

    public data class ExportSave(
        val reply: CompletableDeferred<Outcome<ByteArray>>,
    ) : Slot

    public class ImportSave(
        bytes: ByteArray,
    ) : Slot {
        @get:JvmSynthetic internal val contents: ByteArray = bytes.copyOf()
    }

    public data object Close : Intent
}
