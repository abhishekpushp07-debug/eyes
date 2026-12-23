package studio.engine.director

import kotlinx.coroutines.delay
import studio.kernel.WallClock

public fun interface Sleeper {
    public suspend fun sleep(ms: Long)
}

public class ClockSleeper(
    private val clock: WallClock,
    private val wait: suspend (Long) -> Unit = { delay(it) },
) : Sleeper {
    override suspend fun sleep(ms: Long) {
        val start = clock.monotonicMs()
        wait(ms)
        check(clock.monotonicMs() >= start)
    }
}
