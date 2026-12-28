package studio.engine.director

import studio.engine.vm.Input
import studio.kernel.StoryInstant
import kotlin.math.roundToLong

// The current VM stores interaction ids as Int, including zero.
internal typealias InteractionId = Int

internal data class DeadlineState(
    val interaction: InteractionId,
    val totalMs: Long,
    val remainingMs: Long,
    val closesAt: StoryInstant?,
) {
    init {
        require(totalMs >= 0 && remainingMs in 0..totalMs)
    }
}

internal data class Deadline(val interaction: InteractionId, val totalMs: Long, val remainingMs: Long)

internal class DeadlineProfile(
    private val minSeconds: Double = 25.0,
    private val maxSeconds: Double = 90.0,
    private val curveSeconds: (Double) -> Double,
) {
    init {
        require(minSeconds > 0 && minSeconds <= maxSeconds && maxSeconds.isFinite())
    }

    fun bind(
        interaction: InteractionId,
        now: StoryInstant,
        closesAt: StoryInstant?,
        allowance: Double = 1.0,
        seconds: Int? = null,
    ): DeadlineState {
        require(allowance.isFinite() && allowance > 0)
        val wait = if (seconds != null) {
            require(seconds > 0)
            seconds.toDouble()
        } else {
            requireNotNull(closesAt)
            if (closesAt <= now) return DeadlineState(interaction, 0, 0, closesAt)
            val minutes = Math.subtractExact(closesAt.epochMinute, now.epochMinute)
            val value = curveSeconds(minutes.toDouble())
            require(value.isFinite())
            value.coerceIn(minSeconds, maxSeconds)
        }
        val millis = wait * 1000 * allowance
        require(millis < Long.MAX_VALUE.toDouble())
        val total = millis.roundToLong().coerceAtLeast(1)
        return DeadlineState(interaction, total, total, closesAt)
    }
}

internal enum class DeadlinePause { APP, SETTINGS, CALL }

/** One serial owner. The expiry sink sets the story clock, commits Timeout and clears this occurrence atomically. */
internal class DeadlineTimer(
    initial: DeadlineState,
    private val expire: (StoryInstant?, Input.Timeout) -> Boolean,
) {
    var snapshot: DeadlineState? = initial
        private set
    var run: Any? = null
        private set
    private var lastMs: Long? = null
    private var committing = false

    /** Sample all reasons together. A new or restored timer starts suspended. */
    fun lifecycle(nowMs: Long, blockers: Set<DeadlinePause>): Deadline? = sample(nowMs, blockers.isEmpty())

    fun tick(nowMs: Long, capturedRun: Any?) {
        if (capturedRun != null && capturedRun === run) sample(nowMs, true)
    }

    private fun sample(nowMs: Long, running: Boolean): Deadline? {
        val old = snapshot ?: return null
        val last = lastMs
        if (committing || (last != null && nowMs < last)) return null
        val active = run != null
        val elapsed = if (active) nowMs - checkNotNull(last) else 0L
        val left = if (elapsed < 0 || elapsed >= old.remainingMs) 0 else old.remainingMs - elapsed
        lastMs = nowMs
        snapshot = old.copy(remainingMs = left)
        if (left == 0L && (active || running)) {
            run = null
            committing = true
            try {
                if (expire(old.closesAt, Input.Timeout(old.interaction))) snapshot = null
            } finally {
                committing = false
            }
            return null
        }
        if (active == running) return null
        run = if (running) Any() else null
        return Deadline(old.interaction, old.totalMs, left)
    }
}
