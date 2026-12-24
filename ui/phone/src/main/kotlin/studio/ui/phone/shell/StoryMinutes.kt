package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.kernel.StoryInstant

private const val NO_WAIT = 0L
private const val ONE_MINUTE = 1L
private const val FRAME_MS = 16L

/** Never run ahead of the next timed item. Only a genuine director silence has a clock budget. */
internal data class MinuteWindow(
    val start: StoryInstant,
    val end: StoryInstant?,
    val waitMs: Long,
) {
    suspend fun advance(
        from: StoryInstant,
        show: (StoryInstant) -> Unit,
    ) {
        val target = end ?: return
        val minutes = target - from
        if (minutes <= ONE_MINUTE || waitMs <= NO_WAIT) return
        // Bound the number of wakeups for a long story skip on a short wall-clock budget.
        val steps = minOf(minutes, waitMs / FRAME_MS)
        var elapsed = NO_WAIT
        for (step in ONE_MINUTE until steps) {
            val at = waitMs * step / steps
            delay(at - elapsed)
            show(from + minutes * step / steps)
            elapsed = at
        }
    }
}

private fun SessionState.window(initial: StoryInstant?): MinuteWindow? {
    val current = storyClock ?: view.nextTimed ?: initial ?: return null
    val remaining = director.silence?.remainingMs ?: NO_WAIT
    val waiting = director.mode == DirectorMode.HOLDING || director.mode == DirectorMode.PAUSED
    val next = if (waiting && remaining > NO_WAIT) view.nextTimed else null
    return MinuteWindow(current, next, if (director.mode == DirectorMode.HOLDING) remaining else NO_WAIT)
}

@Composable
internal fun storyMinutes(
    binding: PhoneSession,
    initial: StoryInstant?,
): State<StoryInstant?> =
    produceState(
        binding.owner.state.value
            .window(initial)
            ?.start,
        binding,
        initial,
    ) {
        val windows =
            binding.owner.state
                .map { it.window(initial) }
                .distinctUntilChanged()
        windows.collectLatest { window ->
            if (window == null) {
                value = null
                return@collectLatest
            }
            val end = window.end
            val current = value
            val from = if (end != null && current != null && current in window.start..end) current else window.start
            value = from
            window.advance(from) { value = it }
        }
    }

internal fun StoryInstant?.shadeDate(): String = this?.date?.format().orEmpty()
