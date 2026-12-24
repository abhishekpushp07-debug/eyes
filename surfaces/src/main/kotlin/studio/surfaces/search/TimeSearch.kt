package studio.surfaces.search

import androidx.compose.runtime.Immutable

internal const val FIRST_MINUTE = 0
internal const val LAST_MINUTE = 1439

internal enum class Handle { START, END }

/** Day keys are immutable calendar values. Adjusting a handle always returns a new window. */
@Immutable
internal data class TimeSearch<D>(
    val day: D,
    val start: Int = FIRST_MINUTE,
    val end: Int = LAST_MINUTE,
) {
    init {
        require(start in FIRST_MINUTE..LAST_MINUTE && end in start..LAST_MINUTE)
    }

    fun selectDay(
        candidate: D,
        revealedDays: Set<D>,
    ): TimeSearch<D> = if (candidate in revealedDays) copy(day = candidate) else this

    fun moved(
        handle: Handle,
        minute: Int,
    ): TimeSearch<D> =
        when (handle) {
            Handle.START -> copy(start = minute.coerceIn(FIRST_MINUTE, end))
            Handle.END -> copy(end = minute.coerceIn(start, LAST_MINUTE))
        }

    fun adjust(
        handle: Handle,
        minute: Int,
        countBetween: (D, Int, Int) -> Int,
    ): Pair<TimeSearch<D>, Int> {
        val window = moved(handle, minute)
        return window to countBetween(day, window.start, window.end)
    }
}
