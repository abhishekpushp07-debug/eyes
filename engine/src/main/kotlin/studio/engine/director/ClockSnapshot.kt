package studio.engine.director

import studio.engine.query.callRoles
import studio.engine.vm.closesAt
import studio.kernel.StoryInstant

/** [ms] more have passed since the clocks were last asked. Null when nothing runs. */
internal fun ClockTrack.snapshot(ms: Long): DirectorSnapshot.Clocks? {
    val open = left(ms)
    val run = span
    if (open == null && run == null) return null
    val rest = run?.clock?.let { if (live) it.spend(ms, policy) else it }
    return DirectorSnapshot.Clocks(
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
internal fun Playback.restoreClocks(saved: DirectorSnapshot.Clocks) {
    clocks.span = saved.run()
    saved.question?.takeIf { secondsFor(it) != null }?.let {
        val left = savedCountdown(saved.questionTotalMs, saved.questionMs)
        clocks.resume(it, left, pack.closesAt(it), rings = pack.callRoles(it).isNotEmpty())
    }
    // At rest until the queue does: a recap may lie over it.
    clocks.run(live = false, asked = false)
    showClocks()
}

/** A damaged save gives no time and takes no story with it. */
private fun DirectorSnapshot.Clocks.run(): SpanRun? {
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
