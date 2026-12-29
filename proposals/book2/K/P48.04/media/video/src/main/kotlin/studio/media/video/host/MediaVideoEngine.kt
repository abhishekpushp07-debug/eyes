package studio.media.video.host

import android.view.Surface
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.media.video.fake.FakeVideoEngine

// Contract only. The synthetic timeline is the sole source of frame numbers.
internal class MediaVideoEngine(
    private val lease: DecoderLease,
    private val timeline: FakeVideoEngine,
) : VideoEngine {
    override fun open(clip: ClipRef): ClipPlayback = lease.replace { Viewer(clip, timeline.open(clip)) }

    private inner class Viewer(
        val clip: ClipRef,
        val player: ClipPlayback,
    ) : ClipPlayback by player {
        private var attached = false
        private var stills = !clip.hasSmall && !clip.hasLarge
        private var watching = false

        override fun attach(surface: Surface) {
            if (lease.active !== this || state.value is PlaybackState.Failed) return
            detach()
            player.attach(surface)
            attached = true
        }

        override fun detach() {
            if (lease.active !== this) return
            attached = false
            player.detach()
            lease.pressure()
        }

        override fun play() {
            if (!attached || !lease.visible || lease.active !== this) return
            val at = frame()
            if (watching) return
            val start = if (state.value == PlaybackState.Ended) 0 else at
            if (!stills && !lease.acquire(clip, start)) {
                timeline.loseDecoder()
                stills = true
            }
            if (!stills && !lease.host.takeVoice()) {
                lease.release()
                return
            }
            player.play()
            watching = true
            lease.host.keepScreenOn(true)
        }

        private fun silence() {
            if (!watching) return
            watching = false
            lease.host.keepScreenOn(false)
            if (!stills) lease.host.dropVoice()
        }

        override fun frame(): Int {
            val at = player.frame()
            // A failed accounting read leaves the decoder held after silence has already run.
            if (lease.active === this && (!attached || state.value == PlaybackState.Ended)) {
                silence()
                lease.release()
            }
            return at
        }

        override fun pause() {
            player.pause()
            silence()
            if (lease.active === this && state.value == PlaybackState.Ended) lease.release()
        }

        override fun step(frames: Int) {
            pause()
            player.step(frames)
        }

        override fun seekTo(frame: Int) {
            // Freeze the old clock once. A live seek keeps the decoder, focus and screen.
            player.pause()
            if (state.value == PlaybackState.Ended) frame()
            player.seekTo(frame)
            if (watching) player.play()
        }

        override fun speed(times: Float) {
            player.speed(times)
            if (state.value == PlaybackState.Ended) frame()
        }

        override fun close() {
            if (lease.active !== this) return
            pause()
            lease.close()
            player.close()
        }
    }
}
