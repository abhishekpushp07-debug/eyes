package studio.media.audio

internal enum class FocusChange { GAIN, TRANSIENT_LOSS, PERMANENT_LOSS }

internal enum class Transport { PLAY, PAUSE, STOP }

internal data class BusPlan(
    val transport: Transport,
    val gain: Float,
    val rampMs: Int,
)

/** Recompute a bus plan from all simultaneous interruptions instead of undoing them in arrival order. */
internal class FocusPolicy {
    private var permanent = false
    private var transient = false
    private var background = false
    private var speakerBlocked = false
    private var clipInterrupted = false
    private var speech = false

    /** What speaks wants no music beside it, not even low. Over with the speech. */
    var alone: Boolean = false
    private var rampMs = MIX_RAMP_MS

    fun focus(change: FocusChange) {
        transient = change == FocusChange.TRANSIENT_LOSS
        if (change == FocusChange.PERMANENT_LOSS) permanent = true
        rampMs = if (change == FocusChange.GAIN) RESUME_MS else IMMEDIATE
    }

    fun speaking(active: Boolean) {
        alone = alone && active
        if (clipInterrupted) return
        speech = active
        rampMs = DUCK_MS
    }

    /** Playback notifications cannot authorize speaker output after unplugging. */
    fun resumeClip(): Boolean {
        if (permanent || transient || background || speakerBlocked) return false
        clipInterrupted = false
        rampMs = RESUME_MS
        return true
    }

    fun unplug(allowSpeaker: Boolean) {
        clipInterrupted = true
        speakerBlocked = !allowSpeaker
        speech = false
        rampMs = DUCK_MS
    }

    fun headphonesConnected() {
        speakerBlocked = false
        rampMs = RESUME_MS
    }

    fun foreground(visible: Boolean) {
        background = !visible
        if (!visible) transient = false // Backgrounding abandons the focus request and its callback.
        if (visible) permanent = false
        rampMs = if (visible) RESUME_MS else IMMEDIATE
    }

    fun plan(bus: Bus): BusPlan {
        val transport = transportFor(bus)
        val duck = speech && (bus == Bus.AMBIENT || bus == Bus.TENSION)
        val low = if (alone) SILENT else MINUS_TWELVE_DB
        return BusPlan(transport, if (duck) low else UNITY, if (transport == Transport.PLAY) rampMs else IMMEDIATE)
    }

    private fun transportFor(bus: Bus): Transport =
        when {
            permanent -> Transport.STOP
            background || transient || speakerBlocked -> Transport.PAUSE
            bus == Bus.CLIP && clipInterrupted -> Transport.PAUSE
            else -> Transport.PLAY
        }

    private companion object {
        const val MINUS_TWELVE_DB = 0.25118864f
        const val DUCK_MS = 200
        const val RESUME_MS = 300
        const val IMMEDIATE = 0
    }
}
