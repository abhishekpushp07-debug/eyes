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

    /** Base includes current place selection and settings. Supply null after an end or when idle. */
    fun update(base: Bed, scene: String?, live: Live?, fadeMs: Int) {
        val active = live?.takeIf {
            !it.bed.isNullOrBlank() && !it.muted && !it.cut && (scene == null || scene != it.place)
        }
        val next = if (active == null) base else {
            val level = if (active.floating) 0.25f else 0.5f
            Bed(active.bed, base.gain * level * if (active.lightsDown) 0.5f else 1f)
        }

        // Flush a stream even during a queued crossfade, then restore the latest underlying bed.
        val stop = stream && active == null
        if (stop) change(null, 0)
        if (next.gain != applied.gain) ambient(next.gain)
        if (next.id != (if (stop) null else applied.id)) change(next.id, fadeMs.coerceAtLeast(0))
        applied = next
        stream = active != null
    }
}
