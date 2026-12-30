package studio.media.video.fake

import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine

// Single caller. Pass the test clock's monotonicMs and poll frame() after advancing it.
public class FakeVideoEngine(private val nowMs: () -> Long) : VideoEngine {
    private var active: Playback? = null

    override fun open(clip: ClipRef): ClipPlayback {
        val previous = active
        val next = Playback(clip)
        // Closing can notify a collector that immediately opens a newer clip.
        active = next
        previous?.close()
        return next
    }

    public fun loseDecoder() {
        active?.stills = true
    }

    public fun stillFrame(): Int? = active?.stillFrame()

    public val attached: Boolean get() = active?.surface != null

    private inner class Playback(val clip: ClipRef) : ClipPlayback {
        private val valid = clip.fps > 0 && clip.frameCount > 0
        private val status = MutableStateFlow<PlaybackState>(
            if (valid) PlaybackState.Ready else PlaybackState.Failed("INVALID_CLIP")
        )
        override val state: StateFlow<PlaybackState> = status.asStateFlow()
        var surface: Surface? = null
        var stills = !clip.hasSmall && !clip.hasLarge
        private var closed = false
        private var sampled = 0L
        private var rate = 2L
        private var ticks = 0L

        // 2,000 units per frame retain half-speed fractions across any number of polls.
        override fun frame(): Int = sample(pause = false)

        private fun sample(pause: Boolean): Int {
            if (status.value == PlaybackState.Playing) {
                val now = maxOf(sampled, nowMs())
                val elapsed = now - sampled
                sampled = now
                val perMs = clip.fps * rate
                val end = clip.frameCount * FRAME
                if (elapsed > (end - ticks - 1) / perMs) {
                    ticks = end - 1
                    status.value = PlaybackState.Ended
                } else {
                    ticks += elapsed * perMs
                    // Ended can start another play synchronously. Pause only the sampled run.
                    if (pause) status.value = PlaybackState.Paused((ticks / FRAME).toInt())
                }
            }
            return (ticks / FRAME).toInt()
        }

        fun stillFrame(): Int? {
            if (!valid || !stills) return null
            val at = frame()
            // Sampling can emit Ended and retire this playback before the caller resumes.
            if (closed) return null
            val before = at - at % clip.fps
            val after = before.toLong() + clip.fps
            return if (after < clip.frameCount && after - at < at - before) after.toInt() else before
        }

        override fun attach(surface: Surface) {
            if (valid && !closed) this.surface = surface
        }

        override fun detach() {
            if (surface == null) return
            surface = null
            pause()
        }

        override fun play() {
            if (!valid || closed) return
            frame()
            if (closed || status.value == PlaybackState.Playing) return
            if (status.value == PlaybackState.Ended) ticks = 0
            sampled = nowMs().coerceAtLeast(0L)
            status.value = PlaybackState.Playing
        }

        override fun pause() {
            sample(pause = true)
        }

        override fun seekTo(frame: Int) {
            if (!valid || closed) return
            this.frame()
            if (closed) return
            val target = frame.coerceIn(0, clip.frameCount - 1)
            ticks = target * FRAME
            if (status.value == PlaybackState.Playing) sampled = nowMs().coerceAtLeast(0L)
            else status.value = PlaybackState.Paused(target)
        }

        override fun step(frames: Int) {
            if (!valid || closed) return
            val target = (frame().toLong() + frames).coerceIn(0, clip.frameCount - 1L).toInt()
            if (closed) return
            ticks = target * FRAME
            status.value = PlaybackState.Paused(target)
        }

        override fun speed(times: Float) {
            if (!valid || closed || (times != 0.5f && times != 1f)) return
            frame()
            if (!closed) rate = if (times == 0.5f) 1L else 2L
        }

        override fun close() {
            if (closed) return
            closed = true
            surface = null
            if (active === this) active = null
            pause()
        }
    }

    private companion object {
        const val FRAME = 2_000L
    }
}
