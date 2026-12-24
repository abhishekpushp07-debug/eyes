package studio.apps.chat.live

import kotlin.math.PI
import kotlin.math.sin

private const val FIRST_NUDGE_MS = 20_000L
private const val LAST_NUDGE_MS = 60_000L
private const val NUDGE_MS = 800L
private const val NONE = 0f
private const val FULL = 1f
private const val ONCE = 1
private const val TWICE = 2

internal enum class NudgeTarget { SEND, OPTIONS, PROOF }

internal data class WaitSample(
    val input: Long,
    val target: NudgeTarget,
    val idleMs: Long,
    val paused: Boolean = false,
    val enabled: Boolean = true,
)

internal data class Nudge(
    val target: NudgeTarget,
    val startedAtMs: Long,
) {
    fun fraction(activeMs: Long): Float = ((activeMs - startedAtMs).toFloat() / NUDGE_MS).coerceIn(NONE, FULL)

    fun brightness(progress: Float): Float {
        if (progress <= NONE || progress >= FULL) return NONE
        val cycles = if (target == NudgeTarget.SEND) TWICE else ONCE
        val amplitude = sin(PI * progress * cycles)
        return (amplitude * amplitude).toFloat()
    }
}

/**
 * Consume the director's active idle time for this conversation. A touch resets idleMs in the director
 * without renewing either allowance. Retain this collector while moving away and back to the same input.
 */
internal class IdleNudge {
    private var current: Long? = null
    private var first = false
    private var last = false

    fun advance(
        wait: WaitSample?,
        activeMs: Long,
    ): Nudge? {
        if (wait == null || wait.paused || !wait.enabled) return null
        if (wait.input != current) {
            current = wait.input
            first = false
            last = false
        }
        if (last || wait.idleMs < FIRST_NUDGE_MS) return null
        if (wait.idleMs >= LAST_NUDGE_MS) {
            last = true
        } else if (first) {
            return null
        }
        first = true
        return Nudge(wait.target, activeMs)
    }
}
