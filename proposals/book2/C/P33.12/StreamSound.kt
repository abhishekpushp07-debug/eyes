package studio.media.stream

/** Last selection step of the single ambient writer. The host owns focus, pause and looping. */
internal class StreamSound(
    initial: Bed,
    private val change: (String?, Int) -> Unit,
    private val ambient: (Float) -> Unit,
) {
    data class Bed(val id: String?, val gain: Float) {
        init { require(gain in 0f..1f) }
    }

    data class Live(
        val bed: String?,
        val place: String?,
        val floating: Boolean,
        val muted: Boolean = false,
        val lightsDown: Boolean = false,
        val cut: Boolean = false,
    )

    private var applied = initial
    private var stream = false
    private var opening: Opening? = null
    private var owner: Host? = null

    /** One per live occurrence, retained while paused. Only the lifecycle writer attaches hosts. */
    class Opening {
        internal var lastMs = -1L
        internal var ended = false
    }

    fun attach(next: Opening): Host? {
        if (next.ended) return null
        if (opening !== next) opening?.ended = true
        stopStream()
        opening = next
        return Host(next).also { owner = it }
    }

    inner class Host internal constructor(private val visit: Opening) {
        /** Committed director time, including updates when no stream bed is audible. */
        fun update(activeMs: Long, base: Bed, scene: String?, live: Live?, fadeMs: Int): Boolean {
            if (owner !== this || activeMs < 0 || activeMs < visit.lastMs) return false
            if (visit.ended && live != null) return false
            visit.lastMs = activeMs
            if (live == null || live.cut) visit.ended = true
            mix(base, scene, live, fadeMs)
            return true
        }

        fun pause() {
            if (owner !== this) return
            owner = null
            stopStream()
        }
    }

    private fun stopStream() {
        if (!stream) return
        change(null, 0)
        applied = Bed(null, applied.gain)
        stream = false
    }

    /** Direct single-controller mode only. After attach, live samples must come through that host. */
    fun update(base: Bed, scene: String?, live: Live?, fadeMs: Int) {
        if (opening == null) mix(base, scene, live, fadeMs)
    }

    private fun mix(base: Bed, scene: String?, live: Live?, fadeMs: Int) {
        val active = live?.takeIf {
            !it.bed.isNullOrBlank() && !it.muted && !it.cut && (scene == null || scene != it.place)
        }
        val next = if (active == null) base else {
            val level = if (active.floating) 0.25f else 0.5f
            Bed(active.bed, base.gain * level * if (active.lightsDown) 0.5f else 1f)
        }

        // Cancel the outgoing stream even when a crossfade is queued.
        if (active == null || active.bed != applied.id) stopStream()
        if (next.gain != applied.gain) ambient(next.gain)
        if (next.id != applied.id) change(next.id, fadeMs.coerceAtLeast(0))
        applied = next
        stream = active != null
    }
}
