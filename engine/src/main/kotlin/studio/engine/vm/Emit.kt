package studio.engine.vm

import studio.engine.world.Ctx
import studio.engine.world.EngineFault
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.PinId
import studio.script.model.ir.GrantMode

public enum class CloseReason { CHOSEN, EXPIRED, EXHAUSTED, TIMED_OUT }

/** A main-stream media slot in a specific compiled episode. Never a timeline sequence. */
public data class MediaOrigin(
    val episode: EpisodeKey,
    val operation: Int,
    val contentHash: String,
)

/** Story facts, in the order observed by the director. No presentation time is recorded here. */
public sealed interface Emit {
    public data class HintRevealed(
        val interaction: Int,
        val text: String,
    ) : Emit

    @OptIn(ExperimentalVersionOverloading::class)
    public data class ItemAdded(
        val context: Ctx,
        val item: Item,
        @IntroducedAt("1.1")
        val pc: Int? = null,
        @IntroducedAt("1.2")
        val mediaOrigin: MediaOrigin? = null,
        /** An answer's own lines have no [pc]: the cursor then only holds the place to go on. This names them. */
        @IntroducedAt("1.3")
        val answer: Input.Choose? = null,
    ) : Emit {
        // Older media clients used the third slot for their checked media address.
        @Deprecated("Binary compatibility with the P19 media event", level = DeprecationLevel.HIDDEN)
        public constructor(
            context: Ctx,
            item: Item,
            mediaOrigin: MediaOrigin? = null,
        ) : this(context, item, null, mediaOrigin)

        @Deprecated("Binary compatibility with the P19 media event", level = DeprecationLevel.HIDDEN)
        public fun copy(
            context: Ctx = this.context,
            item: Item = this.item,
            mediaOrigin: MediaOrigin? = this.mediaOrigin,
        ): ItemAdded = ItemAdded(context, item, pc, mediaOrigin, answer)

        @Deprecated("Binary compatibility with the P19 media event", level = DeprecationLevel.HIDDEN)
        @JvmName("component3")
        public fun previousOrigin(): MediaOrigin? = mediaOrigin
    }

    public data class ContextEntered(
        val context: Ctx,
    ) : Emit

    public data class PinGranted(
        val pin: PinId,
        val how: GrantMode,
    ) : Emit

    public data class PinOffered(
        val pin: PinId,
    ) : Emit

    public data class FlagSet(
        val flag: FlagId,
    ) : Emit

    public data class MeterChanged(
        val meter: MeterId,
        val from: Int,
        val to: Int,
    ) : Emit

    public data class ToolMiss(
        val interaction: Int,
        val offerOptions: Boolean = false,
    ) : Emit

    public data class Opened(
        val interaction: Int,
    ) : Emit

    public data class Closed(
        val interaction: Int,
        val how: CloseReason,
    ) : Emit

    public data class PatienceChanged(
        val contact: ContactId,
        val left: Int,
    ) : Emit

    public data class PageOpened(
        val page: Int,
    ) : Emit

    public data class PageCommitted(
        val page: Int,
        val correct: Int,
        val total: Int,
    ) : Emit

    public data class Locked(
        val text: String,
        val endsEpisode: Boolean,
    ) : Emit

    public data class Held(
        val storyMinutes: Int,
    ) : Emit

    public data class Ended(
        val result: EpisodeResult,
    ) : Emit

    public data class Faulted(
        val problem: EngineFault,
    ) : Emit
}
