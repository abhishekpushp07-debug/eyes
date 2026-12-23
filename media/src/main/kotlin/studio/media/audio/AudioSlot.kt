package studio.media.audio

import kotlinx.coroutines.flow.StateFlow
import studio.media.image.PackKey

internal enum class ClipPhase { IDLE, LOADING, PLAYING, PAUSED, ENDED, ERROR }

private const val NORMAL_RATE = 1f
private const val QUICK_RATE = 1.5f
private const val DOUBLE_RATE = 2f

internal enum class ClipSpeed(
    val rate: Float,
) {
    NORMAL(NORMAL_RATE),
    QUICK(QUICK_RATE),
    DOUBLE(DOUBLE_RATE),
}

internal data class ClipState(
    val clip: PackKey? = null,
    val phase: ClipPhase = ClipPhase.IDLE,
    val speed: ClipSpeed = ClipSpeed.NORMAL,
)

/** Position is deliberately absent from the state flow. The draw phase samples it on demand. */
internal interface AudioSlot {
    val state: StateFlow<ClipState>
    val positionMs: Long

    fun play(clip: PackKey)

    fun pause()

    fun seek(positionMs: Long)

    fun speed(value: ClipSpeed)
}
