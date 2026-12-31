package studio.engine.director

import kotlinx.serialization.Serializable
import studio.kernel.StoryInstant
import kotlin.math.ceil

/**
 * Who runs the clocks a player can feel. The policy changes only who lets time run out, never what can happen.
 * [Untimed] stops every one of them and offers "let it pass" instead.
 */
@Serializable
public enum class TimePolicy {
    Standard,
    Extended,
    Untimed,
    ;

    /** How many times as long every clock runs. */
    public val allowance: Long get() = if (this == Extended) THIRDS else ONCE

    /**
     * The open question runs out. Published when it starts, pauses, resumes or changes policy: the screen animates between.
     * Both times are real milliseconds under the current policy. Under [Untimed] they are the written ones, at rest.
     * [untilMs] is the end on the monotonic clock, so that a screen that opens late shows what is left. At rest it is null.
     */
    @OptIn(ExperimentalVersionOverloading::class)
    public data class Deadline(
        val interaction: Int,
        val totalMs: Long,
        val remainingMs: Long,
        val closesAt: StoryInstant?,
        @IntroducedAt("1.1")
        val untilMs: Long? = null,
    )

    /**
     * The phone keeps real time until [endsAt]. Published at the same moments as [Deadline], with the same [untilMs].
     * At the player's pace nothing in it runs out: [totalMs] is zero, and only [startsAt] and [endsAt] say which evening it is.
     */
    @OptIn(ExperimentalVersionOverloading::class)
    public data class Span(
        val totalMs: Long,
        val remainingMs: Long,
        val endsAt: StoryInstant,
        @IntroducedAt("1.1")
        val startsAt: StoryInstant? = null,
        @IntroducedAt("1.2")
        val untilMs: Long? = null,
    )
}

/** Exact in thirds of a millisecond, so that a change of policy in the middle never rounds a player's time away. */
internal data class Countdown(
    val totalMs: Long,
    val left: Long = totalMs.contained() * THIRDS,
) {
    val spent: Boolean get() = left <= NOTHING

    fun total(policy: TimePolicy): Long = totalMs * policy.allowance

    /** Rounded up: a clock that still shows time has some. */
    fun remaining(policy: TimePolicy): Long = ceil(left * policy.allowance / THIRDS.toDouble()).toLong()

    /** The same clock with its end moved to this long after its start. */
    fun endingAfter(ms: Long): Countdown =
        copy(left = (left - (totalMs.contained() - ms.contained()) * THIRDS).coerceAtLeast(NOTHING))

    /** A clock that rests has to be given time as well: a new session stands still until it knows what the player wants. */
    fun atLeast(
        ms: Long,
        policy: TimePolicy,
    ): Countdown {
        val rate = if (policy == TimePolicy.Untimed) TimePolicy.Standard.rate else policy.rate
        return copy(left = maxOf(left, minOf(ms.contained() * rate, totalMs.contained() * THIRDS)))
    }

    fun spend(
        ms: Long,
        policy: TimePolicy,
    ): Countdown = copy(left = (left - ms.contained() * policy.rate).coerceAtLeast(NOTHING))
}

/** The clock of a save, in milliseconds of [TimePolicy.Extended]. A damaged one has no time. */
internal fun savedCountdown(
    totalMs: Long,
    leftMs: Long,
): Countdown {
    val full = Countdown(totalMs.contained() / THIRDS)
    return full.copy(left = leftMs.coerceIn(NOTHING, full.left))
}

private const val NOTHING = 0L
private const val ONCE = 1L
private const val THIRDS = 3L

// A damaged save or a clock that jumps neither gives time nor runs over. Room for thirds and for three times the time.
private const val LONGEST = Long.MAX_VALUE / (THIRDS * THIRDS)

private fun Long.contained(): Long = coerceIn(NOTHING, LONGEST)

private val TimePolicy.rate: Long
    get() =
        when (this) {
            TimePolicy.Standard -> THIRDS
            TimePolicy.Extended -> ONCE
            TimePolicy.Untimed -> NOTHING
        }
