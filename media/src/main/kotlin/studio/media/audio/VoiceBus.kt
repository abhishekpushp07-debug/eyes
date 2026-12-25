package studio.media.audio

import studio.media.image.PackKey

/** Only the current selection can regain focus. Navigating away cancels even a paused selection. */
internal class VoiceBus(
    private val policy: FocusPolicy,
    private val now: () -> Long,
    private val focus: () -> Boolean,
) {
    private var slot: AudioSlot? = null
    private var output: (Float) -> Unit = {}
    private var interrupted: PackKey? = null
    private val ramp = GainRamp()
    private var level = UNITY

    val inUse: Boolean
        get() = interrupted != null || slot?.state?.value?.phase in ACTIVE

    fun attach(
        next: AudioSlot,
        volume: (Float) -> Unit,
    ) {
        disconnect()
        slot = next
        output = volume
        volume(level)
    }

    fun owns(owner: AudioSlot): Boolean = slot === owner

    fun disconnect() {
        val previous = slot
        slot = null
        output = {}
        interrupted = null
        previous?.pause()
        policy.speaking(false)
    }

    fun prepare(owner: AudioSlot): Boolean {
        if (!owns(owner)) return false
        cancel()
        if (!policy.resumeClip() || !focus()) return false
        ramp.initialize(UNITY)
        tick()
        return true
    }

    fun cancel() {
        interrupted = null
    }

    fun pause(transient: Boolean) {
        val current = slot ?: return
        if (!transient) cancel()
        val state = current.state.value
        if (state.phase !in ACTIVE) return
        if (transient) interrupted = state.clip
        current.pause()
    }

    fun regain() {
        val id = interrupted ?: return
        val current = slot ?: return
        interrupted = null
        val state = current.state.value
        if (id != state.clip || state.phase != ClipPhase.PAUSED) return
        if (policy.plan(Bus.CLIP).transport != Transport.PLAY || !focus()) return
        ramp.initialize(SILENT)
        ramp.target(UNITY, now(), policy.plan(Bus.CLIP).rampMs)
        tick()
        current.play(id)
    }

    fun volume(gain: Float) {
        level = gain
        tick()
    }

    /** The voice fade has its own clock, independent of shorter background and settings fades. */
    fun tick(): Boolean {
        if (slot == null) return false
        val gain = ramp.at(now())
        output(level * gain)
        return gain < UNITY
    }

    private companion object {
        val ACTIVE = setOf(ClipPhase.PLAYING, ClipPhase.LOADING)
    }
}
