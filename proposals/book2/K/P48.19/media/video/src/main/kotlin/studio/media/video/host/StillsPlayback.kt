package studio.media.video.host

import android.view.Surface
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine

internal data class ClipPicture(val frame: Int, val picture: Int, val wordsKey: String?)

// One serialized visit owns the timeline, including fractional ticks, through a one-way decoder loss.
internal class StillsPlayback(
    private val clip: ClipRef,
    initial: ClipSize,
    private val decoders: DecoderSessions,
    private val clock: FakeVideoEngine,
    private val wordsAt: (Int) -> String?,
    private val diagnose: (ClipFault) -> Unit,
    private val player: ClipPlayback,
) : ClipPlayback by player {
    var size = initial
        private set
    private val lease = decoders.lease
    private var watching = false
    private var lost = false
    private var attachment: Any? = null
    private val active get() = lease.active === this

    fun picture(): ClipPicture? {
        if (!active || state.value is PlaybackState.Failed) return null
        val at = frame()
        if (!active) return null
        val before = at - at % clip.fps
        val after = before.toLong() + clip.fps
        val picture = when {
            size != ClipSize.STILLS -> at
            after < clip.frameCount && after - at < at - before -> after.toInt()
            else -> before
        }
        return ClipPicture(at, picture, wordsAt(at))
    }

    // Register for each attach and each decoder acquisition. Pause alone retains the decoder.
    fun captureFaults(): (ClipFault) -> Unit {
        val source = attachment
        val decoder = decoders.current
        return report@{ reason ->
            if (!active || state.value is PlaybackState.Failed) return@report
            if (size == ClipSize.STILLS && reason != ClipFault.SURFACE_LOST) return@report
            val decoderFault = when (reason) {
                ClipFault.SURFACE_LOST -> {
                    if (source == null || source !== attachment || !clock.attached) return@report
                    // A lost surface stays lost even when accounting delays the decoder refund.
                    val fallback = lost && size != ClipSize.STILLS
                    lost = true
                    try {
                        detach()
                    } finally {
                        if (fallback && active) useStills(reason)
                    }
                    return@report
                }
                ClipFault.DECODER_ERROR, ClipFault.NO_DECODER -> {
                    if (decoder == null || decoder !== decoders.current || lease.releasePending) return@report
                    true
                }
                ClipFault.DAMAGED_FILE, ClipFault.MODEL_DISABLED -> false
            }
            // Sample completion and commit any live fault before the fallible refund.
            if (!lease.freeze(this, player) || size == ClipSize.STILLS) return@report
            silence()
            if (!decoderFault || state.value != PlaybackState.Ended) useStills(reason)
            if (active) lease.release()
        }
    }

    private fun useStills(reason: ClipFault) {
        size = ClipSize.STILLS
        clock.loseDecoder()
        diagnose(reason)
    }

    override fun attach(surface: Surface) {
        if (!active || state.value is PlaybackState.Failed) return
        detach()
        if (!active) return
        player.attach(surface)
        attachment = Any()
    }

    // A visible, drawable strip can drive silent playback without another decoder surface.
    fun attachStrip() {
        if (!active || size != ClipSize.STILLS || state.value is PlaybackState.Failed) return
        if (clock.attached) detach()
        if (active && attachment == null) attachment = Any()
    }

    override fun detach() {
        if (!active) return
        attachment = null
        player.detach()
        if (active) lease.pressure()
    }

    override fun play() {
        if (!active || state.value is PlaybackState.Failed || !lease.visible || attachment == null) return
        val at = frame()
        if (!active || watching) return
        val start = if (state.value == PlaybackState.Ended) 0 else at
        if (size != ClipSize.STILLS) lease.acquire(clip, start, at) { useStills(ClipFault.NO_DECODER) }
        if (!active) return
        if (size != ClipSize.STILLS && !lease.takeVoice()) return
        watching = true
        lease.host.keepScreenOn(true)
        player.play()
    }

    private fun silence() {
        if (!watching) return
        watching = false
        lease.host.keepScreenOn(false)
        if (size != ClipSize.STILLS) lease.host.dropVoice()
    }

    private fun sync() {
        if (!active) return
        if (state.value != PlaybackState.Playing) silence()
        if (state.value == PlaybackState.Ended || attachment == null || size == ClipSize.STILLS || lease.releasePending) {
            lease.release()
        }
    }

    override fun frame(): Int = player.frame().also { sync() }
    override fun pause() {
        if (lease.freeze(this, player)) sync()
    }

    // Freeze the old clock once, before a move can replace an unpolled Ended with Paused.
    override fun step(frames: Int) {
        pause()
        if (active && !lease.releasePending) player.step(frames)
    }

    override fun seekTo(frame: Int) {
        if (!lease.freeze(this, player)) return
        if (state.value == PlaybackState.Ended || lease.releasePending) sync()
        player.seekTo(frame)
        if (watching) player.play()
    }

    override fun speed(times: Float) = player.speed(times).also { sync() }

    override fun close() = lease.close(this) {
        attachment = null
        silence()
        player.close()
    }
}
