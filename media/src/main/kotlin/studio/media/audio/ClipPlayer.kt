package studio.media.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.media.image.PackKey

/** A transport signals actual playback and terminal outcomes. The handler belongs to this load only. */
internal interface ClipTransport : AutoCloseable {
    val positionMs: Long
    val durationMs: Long?

    fun load(
        clip: PackKey,
        onPhase: (ClipPhase) -> Unit,
    )

    fun resume()

    fun pause()

    fun stop()

    fun seek(positionMs: Long)

    fun speed(value: ClipSpeed)

    fun volume(gain: Float) = Unit
}

/** Single writer on the player application thread. The graph disposes it at session teardown. */
internal class ClipPlayer(
    private val create: () -> ClipTransport,
) : AudioSlot,
    AutoCloseable {
    private var transport: ClipTransport? = null
    private var generation = START
    private var closed = false
    private var loaded = false
    private var gain = UNITY
    private val changes = MutableStateFlow(ClipState())
    override val state: StateFlow<ClipState> = changes.asStateFlow()
    private val current: ClipState get() = changes.value
    override val positionMs: Long
        get() = transport?.positionMs?.coerceAtLeast(START) ?: START

    override fun play(clip: PackKey) = play(clip, current.speed)

    fun play(
        clip: PackKey,
        speed: ClipSpeed,
    ) {
        if (closed) return
        val same = current.clip == clip
        if (same && current.isActive) return
        val resume = same && loaded && current.phase == ClipPhase.PAUSED
        val player = prepareTransport(resume)
        val token = generation
        // Publishing LOADING can synchronously pause, replace or dispose this selection.
        changes.value = ClipState(clip, ClipPhase.LOADING, speed)
        if (token != generation || current.phase != ClipPhase.LOADING) return
        player.speed(current.speed)
        if (resume) {
            player.resume()
        } else {
            loaded = true
            player.load(clip) { phase ->
                if (token == generation) accept(phase)
            }
        }
    }

    private val ClipState.isActive: Boolean
        get() = phase == ClipPhase.PLAYING || phase == ClipPhase.LOADING

    private fun prepareTransport(resume: Boolean): ClipTransport {
        val player =
            transport ?: create().also {
                transport = it
                it.volume(gain)
            }
        if (!resume) {
            generation++
            if (loaded) player.stop()
            loaded = false
        }
        return player
    }

    private fun accept(phase: ClipPhase) {
        if (current.phase == ClipPhase.ERROR || current.phase == ClipPhase.ENDED) return
        if (phase == ClipPhase.PAUSED) return pause()
        if (current.phase == ClipPhase.PAUSED && phase == ClipPhase.PLAYING) {
            transport?.pause()
            return
        }
        if (current.phase == ClipPhase.PAUSED && phase == ClipPhase.LOADING) return
        changes.value = current.copy(phase = phase)
    }

    override fun pause() {
        if (current.phase == ClipPhase.PLAYING || current.phase == ClipPhase.LOADING) {
            val token = generation
            changes.value = current.copy(phase = ClipPhase.PAUSED)
            if (loaded && token == generation && current.phase == ClipPhase.PAUSED) transport?.pause()
        }
    }

    fun volume(level: Float) {
        gain = level.normalizedGain()
        transport?.volume(gain)
    }

    fun onBackground() = pause()

    fun onFocusLost() = pause()

    fun onHeadphonesUnplugged() = pause()

    override fun seek(positionMs: Long) {
        val player = transport ?: return
        if (!loaded || current.phase == ClipPhase.ERROR || current.phase == ClipPhase.IDLE) return
        val duration = player.durationMs?.takeIf { it >= START } ?: Long.MAX_VALUE
        val requested = positionMs.coerceIn(START, duration)
        if (current.phase == ClipPhase.ENDED) {
            if (requested == duration) return
            val token = generation
            // Media3 keeps playWhenReady at end. A seek alone must not restart speech.
            player.pause()
            changes.value = current.copy(phase = ClipPhase.PAUSED)
            if (token != generation) return
        }
        player.seek(requested)
    }

    override fun speed(value: ClipSpeed) {
        if (closed || value == current.speed) return
        changes.value = current.copy(speed = value)
        transport?.speed(current.speed)
    }

    override fun close() {
        if (closed) return
        closed = true
        loaded = false
        generation++
        transport?.close()
        transport = null
        changes.value = ClipState()
    }

    private companion object {
        const val START = 0L
    }
}
