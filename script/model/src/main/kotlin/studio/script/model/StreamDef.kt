@file:UseSerializers(AppIdSerializer::class)

package studio.script.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AppId
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable

/**
 * A broadcast on [app] from its line [open] to its line [end], or until the story goes to another place.
 * [captions] tell what the picture shows. How many watch and what the chat throws in is read from these lines, by [StreamWords].
 */
@Serializable
public data class StreamDef(
    val app: AppId,
    val open: StoryLine,
    @Serializable(with = FrozenListSerializer::class)
    val captions: List<StoryLine> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val effects: List<StreamCue> = emptyList(),
    val end: StoryLine? = null,
)

/** From the line [at] on the picture is like this. */
@Serializable
public data class StreamCue(
    val at: StoryLine,
    val show: StreamEffect,
)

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
