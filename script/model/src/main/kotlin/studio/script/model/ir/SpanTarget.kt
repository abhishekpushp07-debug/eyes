@file:UseSerializers(InstantSerializer::class)

package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.StoryInstant

/** A stretch of story time that may cross midnight, in one lane of the timeline. A declaration without a lane takes any. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@SerialName("span")
public data class SpanTarget(
    val from: StoryInstant,
    val to: StoryInstant,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val lane: String? = null,
) : Target {
    init {
        // Both, because the length of a forged span can run over the end of a number.
        require(from <= to && to - from >= NO_MINUTES)
    }
}

private const val NO_MINUTES = 0L
