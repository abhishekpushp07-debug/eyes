package studio.engine.vm

import studio.engine.world.Ctx
import studio.engine.world.EngineFault
import studio.engine.world.EpisodeResult
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.PinId
import studio.script.model.ir.GrantMode

internal enum class CloseReason { CHOSEN, EXPIRED, EXHAUSTED, TIMED_OUT }

/** Story facts, in the order observed by the director. No presentation time is recorded here. */
public sealed class Emit {
    internal data class HintRevealed(
        val interaction: Int,
        val text: String,
    ) : Emit()

    public data class ItemAdded(
        val context: Ctx,
        val item: Item,
        val pc: Int? = null,
    ) : Emit()

    internal data class ContextEntered(
        val context: Ctx,
    ) : Emit()

    internal data class PinGranted(
        val pin: PinId,
        val how: GrantMode,
    ) : Emit()

    internal data class PinOffered(
        val pin: PinId,
    ) : Emit()

    internal data class FlagSet(
        val flag: FlagId,
    ) : Emit()

    internal data class MeterChanged(
        val meter: MeterId,
        val from: Int,
        val to: Int,
    ) : Emit()

    internal data class ToolMiss(
        val interaction: Int,
        val offerOptions: Boolean = false,
    ) : Emit()

    internal data class Opened(
        val interaction: Int,
    ) : Emit()

    internal data class Closed(
        val interaction: Int,
        val how: CloseReason,
    ) : Emit()

    internal data class PatienceChanged(
        val contact: ContactId,
        val left: Int,
    ) : Emit()

    internal data class PageOpened(
        val page: Int,
    ) : Emit()

    internal data class PageCommitted(
        val page: Int,
        val correct: Int,
        val total: Int,
    ) : Emit()

    internal data class Locked(
        val text: String,
        val endsEpisode: Boolean,
    ) : Emit()

    internal data class Held(
        val storyMinutes: Int,
    ) : Emit()

    internal data class Ended(
        val result: EpisodeResult,
    ) : Emit()

    internal data class Faulted(
        val problem: EngineFault,
    ) : Emit()
}
