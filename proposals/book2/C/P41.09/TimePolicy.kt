package studio.engine.director

/** Durations always enter the director in original script milliseconds. */
enum class TimePolicy(val allowance: Int, val noClocks: Boolean) {
    Standard(1, false),
    Extended(3, false),
    Untimed(1, true)
}

// Stand-in for the host session. Apply both settings on one foreground sample.
fun interface TitleSession {
    fun applyTiming(policy: TimePolicy, eveningRate: RealtimeRun.Rate)
}

fun TitleSession.setTimePolicy(policy: TimePolicy) {
    val rate = when (policy) {
        TimePolicy.Standard -> RealtimeRun.Rate.Standard
        TimePolicy.Extended -> RealtimeRun.Rate.Extended
        TimePolicy.Untimed -> RealtimeRun.Rate.Untimed
    }
    applyTiming(policy, rate)
}

/**
 * Standalone question, incoming call or dialog. Feed foreground time since opening.
 * RealtimeRun alone owns the evening and its embedded questions.
 *
 * The host dispatches each returned intent once. Supply a mandatory exit
 * intent even when no silence outcome is scripted. In that case, pass the
 * ordinary host exit and disable offersSilence. This preserves a timed exit
 * after switching back from Untimed. No clock state enters a world.
 */
class PlayerCountdown<I : Any>(
    originalMs: Long,
    initialPolicy: TimePolicy,
    private val expiry: I,
    private val offersSilence: Boolean = true
) {
    // Track thirds of a script millisecond to preserve progress on live changes.
    private val thirds = 3L
    init { require(originalMs in 1..Long.MAX_VALUE / thirds) }

    private var remaining = originalMs * thirds
    private var policy = initialPolicy
    private var previousMs = 0L
    var finished = false
        private set

    private val spentPerMs get() = thirds / policy.allowance
    val canLetPass get() = !finished && policy.noClocks && offersSilence
    val remainingMs: Long?
        get() = when {
            finished -> 0L
            policy.noClocks -> null
            else -> 1L + (remaining - 1L) / spentPerMs
        }

    fun advanceTo(foregroundMs: Long): I? {
        require(foregroundMs >= previousMs)
        val elapsed = foregroundMs - previousMs
        previousMs = foregroundMs
        if (finished || policy.noClocks) return null
        if (elapsed >= checkNotNull(remainingMs)) {
            finished = true
            return expiry
        }
        remaining -= elapsed * spentPerMs
        return null
    }

    /** Account for the previous rate before applying the new one. */
    fun setTimePolicy(foregroundMs: Long, next: TimePolicy): I? {
        val due = advanceTo(foregroundMs)
        policy = next
        return due
    }

    fun choose(foregroundMs: Long, input: I): I? {
        val due = advanceTo(foregroundMs)
        if (finished) return due
        finished = true
        return input
    }

    fun letPass(foregroundMs: Long): I? {
        val due = advanceTo(foregroundMs)
        if (!canLetPass) return due
        finished = true
        return expiry
    }
}
