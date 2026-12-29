package studio.ui.phone.clock

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import studio.engine.director.TimePolicy

private const val SPENT = 0
private const val NO_TIME = 0L
private const val SHORTEST = 1L

/** The clock on which the engine tells its ends. */
public val LocalMonotonicMs: ProvidableCompositionLocal<() -> Long> =
    staticCompositionLocalOf { SystemClock::elapsedRealtime }

/** A time that runs out, as the engine has told it. Without [untilMs] it stands. */
internal data class Burning(
    val totalMs: Long,
    val remainingMs: Long,
    val untilMs: Long?,
) {
    fun leftMs(now: Long): Long = (untilMs?.minus(now) ?: remainingMs).coerceAtMost(remainingMs).coerceAtLeast(NO_TIME)

    /** Rounded up: a clock that still shows time has some. */
    fun stepsLeft(
        steps: Int,
        now: Long,
    ): Int {
        val total = totalMs.coerceAtLeast(SHORTEST)
        return ((leftMs(now) * steps + total.dec()) / total).toInt().coerceIn(SPENT, steps)
    }
}

internal val TimePolicy.Span.running: Burning get() = Burning(totalMs, remainingMs, untilMs)

/** What is left of the stretch at this moment of [LocalMonotonicMs]. */
public fun TimePolicy.Span.leftMs(now: Long): Long = running.leftMs(now)

/**
 * What is left of [time], in [steps] of the same length. For the draw phase: nothing is composed while it runs, and a frame
 * is asked for only when there is something new to see. It stops with the frames of the app and comes back to the truth.
 */
@Composable
internal fun rememberStepsLeft(
    time: Burning,
    steps: Int,
): IntState {
    val now = LocalMonotonicMs.current
    val left = remember(time, steps, now) { mutableIntStateOf(time.stepsLeft(steps, now())) }
    LaunchedEffect(left) {
        val end = time.untilMs ?: return@LaunchedEffect
        while (left.intValue > SPENT) {
            delay(end - time.totalMs * left.intValue.dec() / steps - now())
            withFrameNanos { left.intValue = time.stepsLeft(steps, now()) }
        }
    }
    return left
}
