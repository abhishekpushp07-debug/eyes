package studio.engine.session

import kotlinx.coroutines.CompletableDeferred
import studio.engine.director.Notice
import studio.engine.director.Pace
import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.kernel.Outcome
import studio.kernel.ThreadId

public sealed interface Intent {
    public data class Play(
        val input: Input,
    ) : Intent

    public data class Focus(
        val ctx: Ctx?,
    ) : Intent

    /** Highest revealed row that actually completed its on-screen dwell. */
    public data class View(
        val thread: ThreadId,
        val through: Int,
        val playback: Long,
    ) : Intent {
        public companion object {
            public operator fun invoke(state: ViewState): Intent = RestoreView(state)
        }
    }

    public data class Unlock(
        val notice: Notice? = null,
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

    public data object AcknowledgeNotice : Intent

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

internal class RestoreView(
    val state: ViewState,
) : Intent
