package studio.engine.director

import studio.kernel.StoryInstant

/** [ms] more have passed since the clocks were last asked. Null when nothing runs. */
internal fun ClockTrack.snapshot(ms: Long): DirectorSnapshot.Clocks? {
    val open = left(ms)
    val run = span
    val question = open?.first ?: metQuestion
    if (question == null && run == null) return null
    val rest = run?.clock?.let { if (live) it.spend(ms, policy) else it }
    return DirectorSnapshot.Clocks(
        question = question,
        questionMs = open?.second.savedMs,
        questionTotalMs = open?.second.savedTotalMs,
        stretch = run?.from?.epochMinute,
        stretchEnd = run?.until?.epochMinute ?: NOTHING,
        stretchMs = rest.savedMs,
        stretchTotalMs = rest.savedTotalMs,
    )
}

/** Runs once, when the rows he has read are back. A question whose time an update took or gave waits like any other. */
internal fun Playback.restoreClocks(saved: DirectorSnapshot.Clocks) {
    clocks.span = saved.run()
    saved.question?.let(clocks::returnsTo)
    saved.question?.takeIf { secondsFor(it) != null && saved.questionTotalMs != NOTHING }?.let {
        clocks.resume(it, savedCountdown(saved.questionTotalMs, saved.questionMs), rings = lastsAsTheRing(it))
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
