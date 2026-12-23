package studio.script.model.ir

import kotlinx.serialization.Serializable
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList

/** A chronological PCM envelope. Playback never needs a second decode to display the waveform. */
@Serializable
@ConsistentCopyVisibility
public data class VoicePeaks private constructor(
    val durationMs: Long,
    @Serializable(with = FrozenListSerializer::class)
    val peaks: List<Int>,
) {
    public constructor(
        durationMs: Long,
        peaks: Collection<Int>,
    ) : this(durationMs, peaks.frozenList())

    public fun valid(): Boolean = durationMs > START && peaks.size == BINS && peaks.all { it in QUIET..LOUD }

    public companion object {
        private const val START = 0L
        private const val QUIET = 0
        private const val LOUD = 255
        private const val BINS = 64
    }
}
