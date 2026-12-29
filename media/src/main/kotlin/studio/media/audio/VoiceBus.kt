package studio.media.audio

import studio.media.image.PackKey

/**
 * Only the current selection can regain focus. Navigating away cancels even a paused selection. A lease lies over the
 * selection: whichever of the two begins to speak silences the other.
 */
internal class VoiceBus(
    private val policy: FocusPolicy,
    private val now: () -> Long,
    private val focus: () -> Boolean,
) {
    private var slot: AudioSlot? = null
    private var output: (Float) -> Unit = {}
    private var interrupted: PackKey? = null
    private var lease: Lease? = null
    private val ramp = GainRamp()
    private var level = UNITY

    private val calling get() = lease?.call == true

    val inUse: Boolean
        get() = lease != null || interrupted != null || slot?.state?.value?.phase in ACTIVE

    fun attach(
        next: AudioSlot,
        volume: (Float) -> Unit,
    ) {
        release()
        slot = next
        output = volume
        volume(level)
    }

    fun owns(owner: AudioSlot): Boolean = slot === owner

    /** A note that a lease has silenced reports its pause late. It must not lift the duck of what speaks now. */
    fun speaks(owner: AudioSlot): Boolean = owns(owner) && lease == null

    /** The page of the notes is gone. A lease is not theirs and goes on. */
    fun release() {
        val previous = slot
        slot = null
        output = {}
        interrupted = null
        previous?.pause()
        if (lease == null) policy.speaking(false)
    }

    fun disconnect() {
        release()
        endLease()
    }

    /**
     * The newest wins, so a page that is gone without closing its lease cannot block the next one. Only a [call] is
     * never silenced by anything but another call.
     */
    fun lease(
        silence: () -> Unit,
        volume: (Float) -> Unit,
        alone: Boolean,
        call: Boolean,
        freed: () -> Unit,
    ): AutoCloseable? {
        if (calling && !call) return null
        pause(false)
        if (!policy.resumeClip() || !focus()) return null
        policy.alone = alone
        ramp.initialize(UNITY)
        volume(level)
        return Lease(silence, volume, call, freed).also { lease = it }
    }

    private fun endLease() {
        val ended = lease ?: return
        lease = null
        policy.speaking(false)
        ended.silence()
    }

    fun prepare(owner: AudioSlot): Boolean {
        if (!owns(owner) || calling) return false
        cancel()
        endLease()
        if (!policy.resumeClip() || !focus()) return false
        ramp.initialize(UNITY)
        tick()
        return true
    }

    fun cancel() {
        interrupted = null
    }

    fun pause(transient: Boolean) {
        endLease()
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
        if (slot == null && lease == null) return false
        val gain = ramp.at(now())
        output(level * gain)
        lease?.volume?.invoke(level * gain)
        return gain < UNITY
    }

    private inner class Lease(
        val silence: () -> Unit,
        val volume: (Float) -> Unit,
        val call: Boolean,
        private val freed: () -> Unit,
    ) : AutoCloseable {
        override fun close() {
            if (lease !== this) return
            lease = null
            freed()
        }
    }

    private companion object {
        val ACTIVE = setOf(ClipPhase.PLAYING, ClipPhase.LOADING)
    }
}
