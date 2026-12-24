package studio.engine.director

import kotlinx.coroutines.delay
import studio.kernel.WallClock

public fun interface Sleeper {
    public suspend fun sleep(ms: Long)
}

/** Keep a sequence of waits on its monotonic schedule. A long suspension starts a new schedule. */
internal class ClockSleeper(
    private val clock: WallClock,
    private val wait: suspend (Long) -> Unit = { delay(it) },
) : Sleeper {
    private var previous: Wake? = null

    override suspend fun sleep(ms: Long) {
        if (ms <= ZERO) return
        val start = clock.monotonicMs()
        val last = previous
        previous = null
        val credit = if (last != null && start == last.at && last.late < ms) last.late else ZERO
        val duration = ms - credit
        wait(duration)
        val end = clock.monotonicMs()
        val late = end - start - duration
        if (late in MIN_DRIFT..MAX_DRIFT) previous = Wake(end, late)
    }

    private data class Wake(
        val at: Long,
        val late: Long,
    )

    private companion object {
        const val ZERO = 0L
        const val MIN_DRIFT = 1L
        const val MAX_DRIFT = 16L
    }
}
