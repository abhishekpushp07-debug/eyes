package studio.engine.director

import kotlinx.serialization.Serializable
import studio.engine.vm.closesAt
import studio.engine.vm.deadlineSeconds
import studio.kernel.StoryInstant

/**
 * What the player had left when the phone was put away. Milliseconds of [TimePolicy.Extended], the finest of the three:
 * nothing is rounded, and the policy is a setting that may be another one when the save is opened.
 */
@Suppress("LongParameterList")
@Serializable
public data class ClockSnapshot(
    /** The question he has seen, by its interaction. One at 0 has run out and says so as soon as it is back. */
    val question: Int? = null,
    val questionMs: Long = 0,
    /** Shorter than the written time when a stretch ended sooner. */
    val questionTotalMs: Long = 0,
    /** The stretch in real time, by the story minutes of its beginning and its end. */
    val stretch: Long? = null,
    val stretchEnd: Long = 0,
    val stretchMs: Long = 0,
    /** 0: it goes at the player's pace and runs out for nobody. */
    val stretchTotalMs: Long = 0,
)

/** [ms] more have passed since the clocks were last asked. Null when nothing runs. */
internal fun ClockTrack.snapshot(ms: Long): ClockSnapshot? {
    val open = left(ms)
    val run = span
    if (open == null && run == null) return null
    val rest = run?.clock?.let { if (live) it.spend(ms, policy) else it }
    return ClockSnapshot(
        question = open?.first,
        questionMs = open?.second.savedMs,
        questionTotalMs = open?.second.savedTotalMs,
        stretch = run?.from?.epochMinute,
        stretchEnd = run?.until?.epochMinute ?: NOTHING,
        stretchMs = rest.savedMs,
        stretchTotalMs = rest.savedTotalMs,
    )
}

/** Runs once, when the rows he has read are back. A question that an update took the time from waits like any other. */
internal fun Playback.restoreClocks(saved: ClockSnapshot) {
    clocks.span = saved.run()
    saved.question?.takeIf { pack.deadlineSeconds(it) != null }?.let {
        clocks.resume(it, savedCountdown(saved.questionTotalMs, saved.questionMs), pack.closesAt(it))
    }
    // At rest until the queue does: a recap may lie over it.
    clocks.run(live = false, asked = false)
    showClocks()
}

/** A damaged save gives no time and takes no story with it. */
private fun ClockSnapshot.run(): SpanRun? {
    val from = stretch ?: return null
    if (stretchEnd - from !in MINUTE..DAY) return null
    val clock = if (stretchTotalMs > NOTHING) savedCountdown(stretchTotalMs, stretchMs) else null
    return SpanRun(StoryInstant(from), StoryInstant(stretchEnd), clock)
}

private val Countdown?.savedMs: Long get() = this?.remaining(TimePolicy.Extended) ?: NOTHING
private val Countdown?.savedTotalMs: Long get() = this?.total(TimePolicy.Extended) ?: NOTHING

private const val NOTHING = 0L
private const val MINUTE = 1L
private const val DAY = 1_440L
