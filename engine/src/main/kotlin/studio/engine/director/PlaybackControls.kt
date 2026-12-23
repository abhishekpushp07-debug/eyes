package studio.engine.director

import kotlinx.collections.immutable.persistentMapOf

internal data class Interruption(
    val at: Long,
    val mode: DirectorMode,
)

internal fun Playback.freeze() {
    if (paused != null || current.mode == DirectorMode.ENDED) return
    interrupt()
    paused = Interruption(clock.monotonicMs(), current.mode)
    if (typingMs > ZERO_MS) waitMs = typingMs
    current = current.copy(mode = DirectorMode.PAUSED, typing = persistentMapOf(), recap = null)
}

internal fun Playback.thaw() {
    val pause = paused ?: return
    paused = null
    val recap = if (clock.monotonicMs() - pause.at > profile.ceilMs) Recap(current.notices) else null
    current = current.copy(mode = pause.mode, typing = dots.active, recap = recap)
}
