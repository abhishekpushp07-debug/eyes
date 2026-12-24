package studio.engine.director

import studio.kernel.WallClock

/** This is the only director wait measured from wall time. Never scale it by the story pace. */
internal fun Gate.remainingMs(clock: WallClock): Long {
    val now = clock.epochMs()
    if (now >= untilEpochMs) return ZERO
    val difference = untilEpochMs - now
    return if (difference < ZERO) Long.MAX_VALUE else difference
}

private const val ZERO = 0L

internal fun Playback.awaitingGate(): Boolean {
    val gate = current.gate ?: return false
    waitMs = gate.remainingMs(clock)
    if (waitMs > ZERO_MS) return true
    current = current.copy(gate = null)
    return false
}
