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
    override fun open(clip: ClipRef): ClipPlayback = lease.replace(clip, timeline) { Viewer(clip, it) }

    private inner class Viewer(
        val clip: ClipRef,
        val player: ClipPlayback,
    ) : ClipPlayback by player {
        private var attachment: Any? = null
        private var stills = !clip.hasSmall && !clip.hasLarge
        private var watching = false

        override fun attach(surface: Surface) {
            if (lease.active !== this || state.value is PlaybackState.Failed) return
            detach()
            if (lease.active !== this || attachment != null || lease.releasePending) return
            player.attach(surface)
            attachment = Any()
        }

        override fun detach() {
            if (lease.active !== this) return
            attachment = null
            player.detach()
            if (lease.active === this && attachment == null) lease.pressure()
        }

        override fun play() {
            val source = attachment ?: return
            if (!lease.visible || lease.active !== this) return
            val at = frame()
            if (lease.active !== this || !lease.visible || watching || attachment !== source) return
            val start = if (state.value == PlaybackState.Ended) 0 else at
            if (!stills) lease.acquire(clip, start, at) {
                timeline.loseDecoder()
                stills = true
            }
            if (!stills && !lease.takeVoice()) return
            watching = true
            lease.host.keepScreenOn(true)
            player.play()
        }

        private fun silence() {
            if (!watching) return
            watching = false
            lease.host.keepScreenOn(false)
            if (!stills) lease.host.dropVoice()
        }

        private fun retireIfNeeded() {
            if (lease.active !== this) return
            if (attachment == null || lease.releasePending || state.value == PlaybackState.Ended) {
                silence()
                lease.release()
            }
        }

        override fun frame(): Int = player.frame().also { retireIfNeeded() }

        // Ended can synchronously start a new run on this same viewer.
        private fun freeze() = lease.freeze(this, player) && state.value != PlaybackState.Playing

        override fun pause() {
            if (!freeze()) return
            silence()
            retireIfNeeded()
        }

        override fun step(frames: Int) {
            pause()
            if (lease.active === this && !lease.releasePending && !watching) player.step(frames)
        }

        override fun seekTo(frame: Int) {
            // Freeze the old clock once. A live seek keeps the decoder, focus and screen.
            if (!freeze()) return
            retireIfNeeded()
            player.seekTo(frame)
            if (watching) player.play()
        }

        override fun speed(times: Float) {
            player.speed(times)
            retireIfNeeded()
        }

        override fun close() = lease.close(this) {
            attachment = null
            silence()
            player.close()
        }
    }
}
