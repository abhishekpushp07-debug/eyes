package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/** Ties a broadcast to the script line at [item]. A cue holds no words of its own. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class StreamCue(
    val item: Int,
    val kind: StreamCueKind,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val effect: StreamEffect? = null,
)

@Serializable public enum class StreamCueKind { Open, Caption, Count, Reaction, Effect, End }

@Serializable public enum class StreamEffect { LightsDown, WhiteOut, Cut }
