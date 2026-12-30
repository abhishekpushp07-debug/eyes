package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.WallClock

private const val NO_WAIT = 0L
private const val ONE_MINUTE = 1L
private const val FRAME_MS = 16L

private data class MinuteWindow(
    val playback: Long,
    val hand: Int?,
    val start: StoryInstant?,
    val end: StoryInstant?,
    val deadlineMs: Long?,
)

/** Bound the wakeups for a long story skip, and reserve the destination minute for its reveal. */
internal suspend fun advanceMinutes(
    from: StoryInstant,
    target: StoryInstant?,
    waitMs: Long,
    show: (StoryInstant) -> Unit,
) {
    val minutes = (target ?: return) - from
    if (minutes <= ONE_MINUTE || waitMs <= NO_WAIT) return
    val steps = minOf(minutes, waitMs / FRAME_MS)
    var elapsed = NO_WAIT
    for (step in ONE_MINUTE until steps) {
        val at = waitMs * step / steps
        delay(at - elapsed)
        show(from + minutes * step / steps)
        elapsed = at
    }
}

private fun SessionState.minuteWindow(initial: StoryInstant?): MinuteWindow {
    val next = view.nextTimed
    val deadline = director.clockWaitUntilMs
    return MinuteWindow(
        playback,
        Phones.inHand(this)?.since,
        storyClock ?: initial ?: view.openingMinute,
        next.takeIf { deadline != null },
        deadline,
    )
}

internal suspend fun StateFlow<SessionState>.walkStoryMinutes(
    initial: StoryInstant?,
    clock: WallClock,
    show: (StoryInstant?) -> Unit,
) {
    val initialPlayback = value.playback
    var last: MinuteWindow? = null
    var displayed: StoryInstant? = null
    map { frame -> frame.minuteWindow(initial.takeIf { frame.playback == initialPlayback }) }
        .distinctUntilChanged()
        .collectLatest { window ->
            // Only another playback or another phone in the hand may start at an earlier minute.
            val previous = displayed.takeIf { last?.playback == window.playback && last?.hand == window.hand }
            last = window
            val authored = window.start
            val from = if (authored != null && previous != null) maxOf(authored, previous) else authored ?: previous
            displayed = from
            show(from)
            if (from != null && window.deadlineMs != null) {
                advanceMinutes(from, window.end, window.deadlineMs - clock.monotonicMs()) {
                    displayed = it
                    show(it)
                }
            }
        }
}

@Composable
internal fun storyMinutes(
    binding: PhoneSession,
    initial: StoryInstant?,
    clock: WallClock,
): State<StoryInstant?> {
    val state = binding.owner.state
    return produceState(state.value.minuteWindow(initial).start, binding, initial, clock) {
        state.walkStoryMinutes(initial, clock) { value = it }
    }
}

internal fun StoryInstant?.shadeDate(knownDay: StoryDate? = null): String = (this?.date ?: knownDay)?.format().orEmpty()
