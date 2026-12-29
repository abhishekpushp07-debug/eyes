@file:UseSerializers(
    AppIdSerializer::class,
    ContactIdSerializer::class,
    FlagExprSerializer::class,
    InstantSerializer::class,
    PinSerializer::class,
    PlaceSerializer::class,
    ThreadIdSerializer::class,
)

package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.AppIdSerializer
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.FrozenMapSerializer
import studio.script.model.ThreadIdSerializer
import studio.script.model.frozenList
import studio.script.model.frozenMap

@Serializable
public sealed interface Op {
    @Serializable
    @SerialName("enter")
    public data class Enter(
        val context: OpContext,
    ) : Op

    @Serializable
    @SerialName("say")
    public data class Say(
        val from: ContactId,
        val body: Body,
        val at: StoryInstant? = null,
        val meta: SayMeta = SayMeta(),
    ) : Op

    @Serializable
    @SerialName("sys")
    public data class Sys(
        val event: SysEvent,
        val at: StoryInstant? = null,
    ) : Op

    @Serializable
    @SerialName("narrate")
    @ConsistentCopyVisibility
    @OptIn(ExperimentalVersionOverloading::class, ExperimentalSerializationApi::class)
    public data class Narrate private constructor(
        @Serializable(with = FrozenListSerializer::class)
        val beats: List<String>,
        val at: StoryInstant? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val forwardedCount: Int? = null,
    ) : Op {
        public constructor(
            beats: Collection<String>,
            at: StoryInstant? = null,
            @IntroducedAt("1.1")
            forwardedCount: Int? = null,
        ) : this(beats.frozenList(), at, forwardedCount)
    }

    @Serializable
    @SerialName("scene")
    @ConsistentCopyVisibility
    public data class Scene private constructor(
        val place: PlaceId,
        @Serializable(with = FrozenListSerializer::class)
        val beats: List<String>,
        val at: StoryInstant? = null,
    ) : Op {
        public constructor(
            place: PlaceId,
            beats: Collection<String>,
            at: StoryInstant? = null,
        ) : this(place, beats.frozenList(), at)
    }

    @Serializable
    @SerialName("grant")
    public data class Grant(
        val pin: PinId,
        val mode: GrantMode = GrantMode.AUTO,
    ) : Op

    @Serializable
    @SerialName("ask")
    public data class Ask(
        val interaction: Int,
    ) : Op

    @Serializable
    @SerialName("page")
    public data class Page(
        val page: Int,
    ) : Op

    @Serializable
    @SerialName("lock")
    public data class Lock(
        val text: String,
        val endsEpisode: Boolean,
        val at: StoryInstant? = null,
    ) : Op

    @Serializable
    @SerialName("hold")
    public data class Hold(
        val storyMinutes: Int,
    ) : Op

    @Serializable
    @SerialName("jump")
    public data class Jump(
        val to: Int,
    ) : Op

    @Serializable
    @SerialName("jumpUnless")
    public data class JumpUnless(
        val expr: FlagExpr,
        val to: Int,
    ) : Op
}

@Serializable
public sealed interface OpContext {
    @Serializable
    @SerialName("thread")
    public data class InThread(
        val id: ThreadId,
    ) : OpContext

    @Serializable
    @SerialName("app")
    public data class InApp(
        val id: AppId,
    ) : OpContext

    @Serializable
    @SerialName("scene")
    public data object InScene : OpContext
}

@Serializable
@ConsistentCopyVisibility
public data class SysEvent private constructor(
    val kind: String,
    @Serializable(with = FrozenMapSerializer::class)
    val fields: Map<String, String> = emptyMap(),
) {
    public companion object {
        public operator fun invoke(
            kind: String,
            fields: Map<String, String> = emptyMap(),
        ): SysEvent = SysEvent(kind, fields.frozenMap())
    }
}

@OptIn(ExperimentalVersionOverloading::class, ExperimentalSerializationApi::class)
@Serializable
public data class SayMeta(
    val forwarded: Boolean = false,
    val delayedStoryMinutes: Int? = null,
    @IntroducedAt("1.1")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val dated: Boolean = false,
    @IntroducedAt("1.2")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val lockKeeps: Boolean = false,
    /** Set beforehand at this moment. Nobody types or taps when the line goes. */
    @IntroducedAt("1.3")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val setAt: StoryInstant? = null,
) {
    val sendsItself: Boolean get() = setAt != null
}

@Serializable public enum class GrantMode { AUTO, MANUAL }
