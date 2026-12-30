package studio.apps.social.live

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import studio.engine.director.TimePolicy
import studio.engine.session.SessionState
import studio.kernel.StoryInstant
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.media.video.host.ClipSurface
import studio.script.model.story.FrameClock
import studio.ui.phone.clock.LocalMonotonicMs
import studio.ui.phone.clock.leftMs
import kotlin.math.abs

private const val START = 0L
private const val FIRST = 0
private const val LOOK_MS = 500L
private const val SHARES_OF_A_SECOND = 4

/** What says where a broadcast is: the stretch of real time around it, or the last minute the story has told. */
@Immutable
internal data class LiveTime(
    val span: TimePolicy.Span?,
    val policy: TimePolicy,
    val told: StoryInstant?,
) {
    /** Nobody holds a broadcast. It stands only where no clock runs at all. */
    val runs: Boolean get() = timed && span?.untilMs != null

    private val timed: Boolean get() = policy != TimePolicy.Untimed && span != null && span.totalMs > START

    /** The place in a film of [filmMs]. Under a longer clock it goes on more slowly, so that the captions still fit. */
    fun placeMs(
        now: Long,
        filmMs: Long,
    ): Long {
        val stretch = span ?: return START
        if (timed) return (stretch.totalMs - stretch.leftMs(now)) / policy.allowance
        val from = stretch.startsAt
        if (from == null || told == null) return START
        val whole = stretch.totalMs.takeIf { it > START } ?: filmMs
        return whole * (told - from).coerceAtLeast(START) / (stretch.endsAt - from).coerceAtLeast(ONE)
    }

    private companion object {
        const val ONE = 1L
    }
}

internal val SessionState.liveTime: LiveTime get() = LiveTime(director.span, director.timePolicy, view.storyClock)

/**
 * The picture of a live room, wherever it stands: in the room or small over something else. It has no place of its own and
 * no pause: whoever comes back sees the room as it is now. Without a film, or while no picture moves, [still] stands there.
 */
@Composable
internal fun liveStage(
    video: VideoEngine?,
    clip: ClipRef?,
    time: LiveTime,
    modifier: Modifier = Modifier,
    still: @Composable (frame: () -> Int) -> Unit,
) {
    val frames = clip?.clock
    if (video == null || clip == null || frames == null) return Box(modifier) { still { FIRST } }
    var film by remember { mutableStateOf<ClipPlayback?>(null) }
    DisposableEffect(video, clip) {
        val opened = video.open(clip)
        film = opened
        onDispose { opened.close() }
    }
    val now = LocalMonotonicMs.current
    val shown = film ?: return Box(modifier) { still { frames.frameAt(time.placeMs(now(), frames.durationMs)) } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(shown, time, lifecycle, now) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { shown.keepUp(time, frames, now) }
    }
    ClipSurface(shown, modifier, still)
}

private suspend fun ClipPlayback.keepUp(
    time: LiveTime,
    frames: FrameClock,
    now: () -> Long,
) {
    do {
        lookUp(time, frames, now())
        delay(LOOK_MS)
    } while (time.runs)
}

/** One look at the clock. A film that runs with it is only set right when it has gone astray. */
internal fun ClipPlayback.lookUp(
    time: LiveTime,
    frames: FrameClock,
    now: Long,
) {
    val frame = frames.frameAt(time.placeMs(now, frames.durationMs))
    if (!time.runs || time.policy != TimePolicy.Standard) {
        pause()
        seekTo(frame)
        return
    }
    if (abs(frame() - frame) > frames.fps / SHARES_OF_A_SECOND) seekTo(frame)
    if (state.value != PlaybackState.Playing && frame < frames.frames.dec()) play()
}
