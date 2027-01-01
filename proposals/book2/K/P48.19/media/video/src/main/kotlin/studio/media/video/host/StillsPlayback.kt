package studio.media.video.host

import android.view.Surface
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine

internal data class ClipPicture(val frame: Int, val picture: Int, val wordsKey: String?)

// One serialized visit owns the timeline, including fractional ticks, through a one-way decoder loss.
internal class StillsPlayback(
    private var clip: ClipRef,
    initial: ClipSize,
    private val hasSmall: Boolean,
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
    private var pausingDecoder: Pair<Any, ClipFault>? = null
    private var replayFault: ClipFault? = null
    // Pressure may return a decoder during pause. Only an actual replacement supersedes it.
    private fun replaced(decoder: Any?) = decoders.current != null && decoder !== decoders.current
    private val liveFault get() = pausingDecoder?.takeIf {
        !replaced(it.first) && state.value is PlaybackState.Paused
    }?.second

    // Only a fault affecting the entire visit follows a replay started by a state observer.
    private inline fun <T> duringPause(fault: ClipFault?, pause: () -> T): T {
        val outer = replayFault
        replayFault = fault ?: outer
        return try {
            pause()
        } finally {
            replayFault = outer
        }
    }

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
                        duringPause(if (fallback) reason else null) { detach() }
                    } finally {
                        if (fallback && active) useStills(reason)
                    }
                    return@report
                }
                ClipFault.DECODER_ERROR, ClipFault.NO_DECODER -> {
                    if (decoder == null || decoder !== decoders.current || lease.releasePending) return@report
                    if (pausingDecoder?.first === decoder) return@report
                    true
                }
                ClipFault.DAMAGED_FILE, ClipFault.MODEL_DISABLED -> false
            }
            // A synchronous Paused observer can close this visit before freeze returns.
            val outer = pausingDecoder
            if (decoderFault) pausingDecoder = checkNotNull(decoder) to reason
            val frozen = try {
                val ready = duringPause(if (decoderFault) null else reason) { lease.freeze(this, player) }
                // Nested pressure can defer the refund without retiring the paused visit.
                if (!ready && active && lease.releasePending && (!decoderFault || liveFault != null)) {
                    silence()
                    useStills(reason)
                }
                ready && (!decoderFault || pausingDecoder != null)
            } finally {
                if (decoderFault) pausingDecoder = outer
            }
            if (!frozen || size == ClipSize.STILLS) return@report
            // An Ended observer may already be replaying on a new decoder in this visit.
            if (decoderFault && replaced(decoder)) return@report
            silence()
            if (!decoderFault || state.value != PlaybackState.Ended) useStills(reason)
            if (active) lease.release()
        }
    }

    private fun useStills(reason: ClipFault) {
        if (size == ClipSize.STILLS) return
        size = ClipSize.STILLS
        if (active) clock.loseDecoder()
        diagnose(liveFault ?: reason)
    }

    override fun attach(surface: Surface) {
        if (!active || state.value is PlaybackState.Failed) return
        detach()
        if (!active || attachment != null || lease.releasePending) return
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
        sample {
            if (clock.attached) player.detach() else player.pause()
        }
    }

    override fun play() {
        val source = attachment ?: return
        if (!active || state.value is PlaybackState.Failed || !lease.visible) return
        // A live fault survives a Paused observer's resume, unlike a completed decoder at Ended.
        (liveFault ?: replayFault)?.let {
            silence()
            useStills(it)
        }
        val at = frame()
        if (!active || !lease.visible || watching || source !== attachment || lease.releasePending) return
        val start = if (state.value == PlaybackState.Ended) 0 else at
        if (size == ClipSize.LARGE) decoders.acquire(clip, start, at) {
            if (it == Admission.MISSING && hasSmall) {
                clip = clip.copy(hasLarge = false, hasSmall = true)
                size = ClipSize.SMALL
            } else refused(it)
        }
        if (size == ClipSize.SMALL) decoders.acquire(clip, start, at, ::refused)
        if (!active) return
        if (size != ClipSize.STILLS && !lease.takeVoice()) return
        watching = true
        lease.host.keepScreenOn(true)
        player.play()
    }

    private fun refused(result: Admission) {
        useStills(if (result == Admission.MISSING) ClipFault.DAMAGED_FILE else ClipFault.NO_DECODER)
    }

    private fun silence() {
        if (!watching) return
        watching = false
        lease.host.keepScreenOn(false)
        if (size != ClipSize.STILLS) lease.host.dropVoice()
    }

    private fun sync() {
        if (!active) return
        // A seek or replay can leave Ended before the original pause returns, even without a decoder.
        if (state.value == PlaybackState.Ended) pausingDecoder = null
        if (state.value != PlaybackState.Playing) silence()
        if (state.value == PlaybackState.Ended || attachment == null || size == ClipSize.STILLS || lease.releasePending) {
            lease.release()
        }
    }

    // A synchronous observer may catch a failed refund. Only a later command may retry it.
    private inline fun <T> sample(read: () -> T): T {
        val retry = lease.releasePending
        val value = read()
        if (retry || !lease.releasePending) sync()
        return value
    }

    override fun frame(): Int = sample { player.frame() }
    override fun pause() {
        if (lease.freeze(this, player)) sync()
    }

    // Freeze the old clock once, before a move can replace an unpolled Ended with Paused.
    override fun step(frames: Int) {
        pause()
        if (active && !lease.releasePending && !watching) player.step(frames)
    }

    override fun seekTo(frame: Int) {
        if (!lease.freeze(this, player) || state.value == PlaybackState.Playing) return
        if (state.value == PlaybackState.Ended || lease.releasePending) sync()
        player.seekTo(frame)
        if (watching) player.play()
    }

    override fun speed(times: Float) = sample { player.speed(times) }

    override fun close() = lease.close(this) {
        attachment = null
        silence()
        liveFault?.let(::useStills)
        player.close()
    }
}
