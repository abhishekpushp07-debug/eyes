package studio.script.model.ir

enum class StreamCueKind { Open, Caption, Count, Reaction, Effect, End }
enum class StreamEffect { LightsDown, WhiteOut, Cut }

/** Text, counts, reactions and opening metadata belong to the referenced item. */
data class StreamCue(val item: Int, val kind: StreamCueKind, val effect: StreamEffect? = null)
