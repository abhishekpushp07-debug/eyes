package studio.surfaces.field

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis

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

    /** Up to the [last] minute. Whoever comes back to the page goes on where he left it. */
    suspend fun run(last: Int) {
        var before = withFrameMillis { it }
        while (!over) {
            withFrameMillis { now ->
                pass((now - before).coerceAtMost(LONGEST), last)
                before = now
            }
        }
    }

    /** The end is never hurried: it is what he sent them for. */
    private fun pass(
        ms: Long,
        last: Int,
    ) {
        val end = minute >= last
        part += ms * (if (fast && !end) QUICK else PLAIN) / MINUTE
        if (part < FULL) return
        part = NONE
        if (end) over = true else minute++
    }

    private companion object {
        const val START = 0
        const val NONE = 0f
        const val FULL = 1f
        const val PLAIN = 1f
        const val QUICK = 4f

        /** A minute of the story in milliseconds. */
        const val MINUTE = 3_000f

        /** A phone that was away gives back one long step. */
        const val LONGEST = 100L
    }
}
