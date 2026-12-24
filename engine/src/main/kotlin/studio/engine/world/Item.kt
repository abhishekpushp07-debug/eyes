package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.CardId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.script.model.ir.ActionGlyph
import studio.script.model.ir.Body
import studio.script.model.ir.SayMeta
import studio.script.model.ir.SysEvent

/** A date labels an old message. Only a time of day can advance the story. */
internal val Item.storyTime: StoryInstant?
    get() = if (this is Item.Bubble && meta.dated) null else at

public sealed interface Item {
    public val seq: Int
    public val at: StoryInstant?

    public data class Bubble(
        override val seq: Int,
        override val at: StoryInstant?,
        val from: ContactId,
        val body: Body,
        val meta: SayMeta = SayMeta(),
    ) : Item

    public data class Pill(
        override val seq: Int,
        override val at: StoryInstant?,
        val event: SysEvent,
    ) : Item

    @ConsistentCopyVisibility
    @OptIn(ExperimentalVersionOverloading::class)
    public data class Narration private constructor(
        override val seq: Int,
        override val at: StoryInstant?,
        val beats: PersistentList<String>,
        val forwardedCount: Int? = null,
    ) : Item {
        public constructor(
            seq: Int,
            at: StoryInstant?,
            beats: Collection<String>,
            @IntroducedAt("1.1")
            forwardedCount: Int? = null,
        ) : this(seq, at, beats.toPersistentList(), forwardedCount)
    }

    public data class SceneHeader(
        override val seq: Int,
        override val at: StoryInstant?,
        val place: PlaceId,
    ) : Item

    public data class PinDrop(
        override val seq: Int,
        override val at: StoryInstant?,
        val pin: PinId,
    ) : Item

    @OptIn(ExperimentalVersionOverloading::class)
    public data class PlayerAction(
        override val seq: Int,
        override val at: StoryInstant?,
        val label: String,
        @IntroducedAt("1.1")
        val glyph: ActionGlyph? = null,
    ) : Item

    public data class CardEarned(
        override val seq: Int,
        override val at: StoryInstant?,
        val series: CardId,
        val n: Int,
        val text: String,
    ) : Item

    /** Only the previously delivered lock preview may survive deletion when the binding opts in. */
    @OptIn(ExperimentalVersionOverloading::class)
    public data class Deleted(
        override val seq: Int,
        override val at: StoryInstant?,
        val from: ContactId,
        @IntroducedAt("1.1")
        val lockKeeps: Boolean = false,
    ) : Item {
        public constructor(original: Bubble) : this(original.seq, original.at, original.from, original.meta.lockKeeps)
    }
}
