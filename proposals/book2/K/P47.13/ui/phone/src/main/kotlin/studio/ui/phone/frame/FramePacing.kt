package studio.ui.phone.frame

/** One serialized owner per window. Submit all active motions on changes, never from a frame loop. */
internal class FramePacing(private val sink: Sink) {
    enum class Motion(val maximumHz: Float) {
        READING(0f),
        SCROLL(Float.POSITIVE_INFINITY),
        GESTURE(Float.POSITIVE_INFINITY),
        TRANSITION(Float.POSITIVE_INFINITY),
        REVEAL(60f),
        TYPING(60f),
        CAPTION(60f),
        WAVEFORM(60f),
        GRAIN(24f),
        CLOCK(24f),
    }

    /** A null rate releases an earlier request. Calls must be synchronous and non-reentrant. */
    interface Sink {
        fun view(region: String, hz: Float?)
        fun window(hz: Float?)
    }

    private val votes = mutableMapOf<String, Float>()
    private var windowHz: Float? = null

    /** Supply the supported peak and a complete snapshot. An empty snapshot releases every vote. */
    fun update(
        peakHz: Float,
        batterySaver: Boolean,
        perView: Boolean,
        regions: Map<String, Set<Motion>>,
    ) {
        require(peakHz.isFinite() && peakHz > 0f)
        val limit = if (batterySaver) minOf(peakHz, 60f) else peakHz
        val requested = mutableMapOf<String, Float>()
        var highest = 0f
        for ((region, active) in regions) {
            val hz = minOf(limit, active.maxOfOrNull { it.maximumHz } ?: 0f)
            if (hz == 0f) continue
            if (perView) requested[region] = hz else highest = maxOf(highest, hz)
        }

        val iterator = votes.keys.iterator()
        while (iterator.hasNext()) {
            val region = iterator.next()
            if (region !in requested) {
                sink.view(region, null)
                iterator.remove()
            }
        }
        val window = highest.takeIf { it > 0f }
        if (window != windowHz) {
            sink.window(window)
            windowHz = window
        }
        for ((region, hz) in requested) {
            if (votes[region] == hz) continue
            sink.view(region, hz)
            votes[region] = hz
        }
    }
}
