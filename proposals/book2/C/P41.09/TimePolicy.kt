package studio.engine.director

/** Durations always enter the director in original script milliseconds. */
enum class TimePolicy(val allowance: Int, val rate: RealtimeRun.Rate) {
    Standard(1, RealtimeRun.Rate.Standard),
    Extended(3, RealtimeRun.Rate.Extended),
    Untimed(1, RealtimeRun.Rate.Untimed);

    val noClocks get() = this == Untimed
}

// Stand-in for the host session. Apply both settings on one foreground sample.
fun interface TitleSession {
    fun applyTiming(policy: TimePolicy, eveningRate: RealtimeRun.Rate)
}

fun TitleSession.setTimePolicy(policy: TimePolicy) = applyTiming(policy, policy.rate)

/** An embedded question and the evening's next group are two different actions. */
fun RealtimeRun.Host.passQuestion(nowMs: Long, item: Int): Boolean =
    prompt(nowMs, item)?.untimed == true && choose(nowMs, item, null)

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
    private val originalMs: Long,
    initialPolicy: TimePolicy,
    private val expiry: I,
    private val offersSilence: Boolean = true
) {
    /** The slot owner binds one visit, revision and expiry intent. Preferences stay outside the save. */
    data class Snapshot(val originalMs: Long, val remainingThirds: Long, val offersSilence: Boolean) {
        init {
            require(originalMs in 1..Long.MAX_VALUE / thirds)
            require(remainingThirds in 1..originalMs * thirds)
        }
    }

    interface Handoff {
        fun publish(snapshot: Snapshot): Boolean
        fun claim(): Snapshot?
    }

    companion object {
        private const val thirds = 3L

        /** A new host starts its foreground time at zero and reads today's policy from settings. */
        fun <I : Any> resume(slot: Handoff, initialPolicy: TimePolicy, expiry: I): PlayerCountdown<I>? {
            val saved = slot.claim() ?: return null
            return PlayerCountdown(saved.originalMs, initialPolicy, expiry, saved.offersSilence).apply {
                remaining = saved.remainingThirds
            }
        }
    }

    init { require(originalMs in 1..Long.MAX_VALUE / thirds) }

    private var remaining = originalMs * thirds
    private var policy = initialPolicy
    private var previousMs = 0L
    private var retired = false
    val finished get() = retired || remaining == 0L

    private val spentPerMs get() = thirds / policy.allowance
    val canLetPass get() = !finished && policy.noClocks && offersSilence
    val nominalMs get() = if (finished) 0L else 1L + (remaining - 1) / thirds
    val remainingMs: Long?
        get() = when {
            finished -> 0L
            policy.noClocks -> null
            else -> 1L + (remaining - 1L) / spentPerMs
        }

    /** Transfer the last foreground sample. An indeterminate publish stays retired until reconciled. */
    fun handoff(slot: Handoff): Boolean {
        if (finished) return false
        retired = true
        if (slot.publish(Snapshot(originalMs, remaining, offersSilence))) return true
        retired = false
        return false
    }

    fun advanceTo(foregroundMs: Long): I? {
        if (retired) return null
        require(foregroundMs >= previousMs)
        val elapsed = foregroundMs - previousMs
        previousMs = foregroundMs
        if (finished || policy.noClocks) return null
        if (elapsed >= checkNotNull(remainingMs)) {
            remaining = 0L
            return expiry
        }
        remaining -= elapsed * spentPerMs
        return null
    }

    /** Account for the previous rate before applying the new one. */
    fun setTimePolicy(foregroundMs: Long, next: TimePolicy): I? {
        val due = advanceTo(foregroundMs)
        if (!finished) policy = next
        return due
    }

    fun choose(foregroundMs: Long, input: I): I? {
        val due = advanceTo(foregroundMs)
        if (finished) return due
        remaining = 0L
        return input
    }

    fun letPass(foregroundMs: Long): I? {
        val due = advanceTo(foregroundMs)
        if (!canLetPass) return due
        remaining = 0L
        return expiry
    }
}
