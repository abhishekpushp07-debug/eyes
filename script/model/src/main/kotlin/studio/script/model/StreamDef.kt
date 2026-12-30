@file:UseSerializers(AppIdSerializer::class, AssetIdSerializer::class)

package studio.script.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.script.model.story.Shows
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable
import studio.script.model.story.Words

/**
 * A broadcast on [app] from its line [open] to its line [end], or until the story goes to another place.
 * [captions] tell what the picture shows. What they and [open] say about viewers and the chat is in [counts]: the compiler
 * finds it, because the words on the screen may be in another language. [clip] is the picture itself; without one the lines tell it.
 */
@Serializable
@Suppress("LongParameterList")
public data class StreamDef(
    val app: AppId,
    val open: StoryLine,
    @Serializable(with = FrozenListSerializer::class)
    val captions: List<StoryLine> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val effects: List<StreamCue> = emptyList(),
    val end: StoryLine? = null,
    @Serializable(with = FrozenListSerializer::class)
    val counts: List<StreamCount> = emptyList(),
    @Words(false) val id: String = "",
    @Shows("clip")
    val clip: AssetId? = null,
)

/** From the line [at] on the picture is like this. */
@Serializable
public data class StreamCue(
    val at: StoryLine,
    val show: StreamEffect,
)

/** From the part number [beat] of the line [at] on, so many watch and the chat throws in these symbols. */
@Serializable
public data class StreamCount(
    val at: StoryLine,
    val beat: Int = 1,
    val viewers: Long? = null,
    @Words(false) val reactions: String? = null,
) {
    init {
        require(viewers == null || viewers >= NOBODY) { "viewers cannot be less than 0" }
    }
}

@Serializable
public enum class StreamEffect {
    @SerialName("lights-down")
    LightsDown,

    @SerialName("white-out")
    WhiteOut,

    @SerialName("cut")
    Cut,
}

/** The table `stream` of an episode, one `[[stream]]` for each broadcast. */
@Serializable
public data class StreamTable(
    @Serializable(with = FrozenListSerializer::class)
    val stream: List<StreamDef> = emptyList(),
) {
    public companion object {
        public val TABLE: StoryTable<StreamTable> = StoryTable("stream", serializer(), picture = true)
    }
}

private const val NOBODY = 0
