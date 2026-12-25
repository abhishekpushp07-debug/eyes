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

    /** A clip that was heard to its end stands at its beginning again. */
    override val positionMs: Long
        get() = if (current.phase == ClipPhase.ENDED) START else transport?.positionMs?.coerceAtLeast(START) ?: START

    override fun play(clip: PackKey) {
        if (closed) return
        val player =
            transport ?: create().also {
                transport = it
                it.volume(gain)
            }
        if (current.clip == clip && continueCurrent(player)) return
        val token = ++generation
        if (loaded) player.stop()
        loaded = false
        if (!begin(ClipState(clip, speed = current.speed), token)) return
        player.speed(current.speed)
        loaded = true
        player.load(clip) { phase ->
            if (token == generation) accept(phase)
        }
    }

    private fun continueCurrent(player: ClipTransport): Boolean {
        if (current.phase == ClipPhase.PLAYING || current.phase == ClipPhase.LOADING) return true
        if (!loaded || current.phase != ClipPhase.PAUSED) return false
        if (begin(current, generation)) player.resume()
        return true
    }

    /** Immediate observers may replace, pause or dispose the session as LOADING is published. */
    private fun begin(
        state: ClipState,
        token: Long,
    ): Boolean {
        changes.value = state.copy(phase = ClipPhase.LOADING)
        return token == generation && current.phase == ClipPhase.LOADING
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
        if (current.phase == ClipPhase.ENDED && requested < duration) {
            val token = generation
            changes.value = current.copy(phase = ClipPhase.PAUSED)
            if (token != generation) return
        }
        player.seek(requested)
    }

    override fun speed(value: ClipSpeed) {
        if (closed || value == current.speed) return
        changes.value = current.copy(speed = value)
        transport?.speed(value)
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
