package studio.media.video.fake

import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.ClipSequence
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.media.video.api.granted
import studio.media.video.time.Timeline
import java.util.EnumMap

private const val ONE = 1
private const val FIRST_FRAME = 0
private const val HALF = 0.5f
private const val NORMAL = 1f
internal const val INVALID_CLIP: String = "INVALID_CLIP"

/**
 * The whole contract on the clock of a test: no file, no thread, no decoder. Move the clock, then read `frame()`, or
 * call [poll] when only the state is watched. With [instant] off a clip stays Opening until [FakePlayback.ready].
 */
public class FakeVideoEngine(
    private val nowMs: () -> Long,
    decoders: Int = ONE,
    private val instant: Boolean = true,
) : VideoEngine {
    private val permits = MutableStateFlow(decoders)
    private val clips = EnumMap<ClipRole, FakePlayback>(ClipRole::class.java)
    override val decoders: StateFlow<Int> = permits.asStateFlow()

    /** The phone takes a decoder away or gives one back, as heat, memory or another app would. */
    public fun permit(count: Int) {
        permits.value = count
        share()
    }

    public fun at(role: ClipRole): FakePlayback? = clips[role]

    public fun poll(): Unit = clips.values.forEach { it.frame() }

    override fun open(
        clip: ClipRef,
        role: ClipRole,
    ): FakePlayback {
        val ready = clips[ClipRole.NEXT]?.takeIf { role == ClipRole.MAIN && it.clip == clip }
        if (ready != null) clips.remove(ClipRole.NEXT)
        return install(role, ready ?: FakePlayback(clip, false, nowMs, this))
    }

    override fun sequence(
        first: ClipRef,
        loop: Boolean,
    ): FakePlayback = install(ClipRole.MAIN, FakePlayback(first, loop, nowMs, this))

    private fun install(
        role: ClipRole,
        playback: FakePlayback,
    ): FakePlayback {
        clips.remove(role)?.close()
        clips[role] = playback
        if (instant) playback.ready()
        share()
        return playback
    }

    internal fun closed(playback: FakePlayback) {
        clips.values.remove(playback)
        share()
    }

    private fun share() {
        val granted = clips.keys.granted(permits.value)
        clips.forEach { (role, playback) -> playback.decoder(role in granted) }
    }
}

public class FakePlayback internal constructor(
    first: ClipRef,
    loop: Boolean,
    private val nowMs: () -> Long,
    private val engine: FakeVideoEngine,
) : ClipSequence {
    private val timeline = first.clock?.let { Timeline(first, it, loop, nowMs) }
    private val status =
        MutableStateFlow(if (timeline == null) PlaybackState.Failed(INVALID_CLIP) else PlaybackState.Opening)
    private val moving = MutableStateFlow(false)
    private val piece = MutableStateFlow(first.assetId)
    private var decoder = false
    private var surface = false
    private var closed = false

    internal val clip: ClipRef = first
    override val state: StateFlow<PlaybackState> = status.asStateFlow()
    override val live: StateFlow<Boolean> = moving.asStateFlow()
    override val current: StateFlow<AssetId> = piece.asStateFlow()

    /** The first picture has come. */
    public fun ready() {
        if (status.value == PlaybackState.Opening) status.value = PlaybackState.Ready
        show()
    }

    /** A clip that cannot run any more, such as a file that is gone. */
    public fun fail(reason: String) {
        timeline?.pause()
        status.value = PlaybackState.Failed(reason)
        show()
    }

    override fun frame(): Int {
        val timeline = timeline ?: return FIRST_FRAME
        val frame = timeline.frame()
        piece.value = timeline.clip.assetId
        if (timeline.ended && status.value == PlaybackState.Playing) status.value = PlaybackState.Ended
        return frame
    }

    override fun attach(surface: Surface): Unit = attach()

    /** For a test without Android: a surface is there. */
    public fun attach() {
        surface = !closed
        show()
    }

    override fun detach() {
        surface = false
        show()
    }

    override fun play(): Unit =
        change {
            play()
            PlaybackState.Playing
        }

    override fun pause() {
        if (status.value != PlaybackState.Playing) return
        change {
            pause()
            if (ended) PlaybackState.Ended else PlaybackState.Paused(frame())
        }
    }

    override fun seekTo(frame: Int): Unit =
        change {
            seekTo(frame)
            if (running) PlaybackState.Playing else PlaybackState.Paused(frame())
        }

    override fun step(frames: Int): Unit =
        change {
            step(frames)
            PlaybackState.Paused(frame())
        }

    override fun speed(times: Float) {
        if (times == HALF || times == NORMAL) timeline?.half(times == HALF)
    }

    override fun next(
        clip: ClipRef,
        loop: Boolean,
    ) {
        val clock = clip.clock ?: return fail(INVALID_CLIP)
        change {
            next(clip, clock, loop)
            if (running) PlaybackState.Playing else status.value
        }
        frame()
    }

    override fun close() {
        if (closed) return
        pause()
        closed = true
        detach()
        engine.closed(this)
    }

    internal fun decoder(granted: Boolean) {
        decoder = granted
        show()
    }

    private fun change(act: Timeline.() -> PlaybackState) {
        if (closed || status.value is PlaybackState.Failed) return
        status.value = timeline?.act() ?: return
    }

    private fun show() {
        val shown = status.value != PlaybackState.Opening && status.value !is PlaybackState.Failed
        moving.value = shown && decoder && surface
    }
}
