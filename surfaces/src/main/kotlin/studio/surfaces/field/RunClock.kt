package studio.surfaces.field

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** The minutes after an order. They pass by themselves: he can let them pass faster, never stop them or turn them back. */
@Stable
internal class RunClock(
    minute: Int = START,
) {
    /** What happened up to this minute is on the screen. */
    var minute: Int by mutableIntStateOf(minute)
        private set

    /** How much of the next one is gone. Only placing and drawing read it, so a marker moves without composing anything. */
    var part: Float by mutableFloatStateOf(NONE)
        private set
    var fast: Boolean by mutableStateOf(false)
        private set

    /** The last step was shown, and long enough to be seen. */
    var over: Boolean by mutableStateOf(false)
        private set

    fun hurry() {
        fast = true
    }

    /** Without a clock: to this [minute], or to the end when none is left. */
    fun next(minute: Int?) {
        part = NONE
        if (minute == null) over = true else this.minute = minute
    }

    /**
     * Up to the [last] minute. In each of them [say] is what there is to say: the next one waits for it, however
     * fast he goes. Whoever comes back to the page goes on where he left it.
     */
    suspend fun run(
        last: Int,
        say: suspend (Int) -> Unit,
    ) {
        while (!over) {
            coroutineScope {
                launch { say(minute) }
                whileSeen { ms -> walk(ms, end = minute >= last) }
            }
            if (minute >= last) {
                over = true
            } else {
                part = NONE
                minute++
            }
        }
    }

    /** True while the minute lasts. The end is never hurried: it is what he sent them for. */
    private fun walk(
        ms: Long,
        end: Boolean,
    ): Boolean {
        part = (part + ms * (if (fast && !end) QUICK else PLAIN) / MINUTE).coerceAtMost(FULL)
        return part < FULL
    }

    private companion object {
        const val START = 0
        const val NONE = 0f
        const val FULL = 1f
        const val PLAIN = 1f
        const val QUICK = 4f

        /** A minute of the story in milliseconds. */
        const val MINUTE = 3_000f
    }
}

/** Calls [step] with the milliseconds since the last picture until it says no. Nothing passes while nobody can see it. */
internal suspend fun whileSeen(step: (Long) -> Boolean) {
    var before = withFrameMillis { it }
    var more = true
    while (more) {
        withFrameMillis { now ->
            more = step((now - before).coerceAtMost(LONGEST))
            before = now
        }
    }
}

/** So long something stands on the screen. */
internal suspend fun stay(ms: Long) {
    var left = ms
    whileSeen { gone ->
        left -= gone
        left > NOTHING
    }
}

private const val NOTHING = 0L

/** A phone that was away gives back one long step. */
private const val LONGEST = 100L
