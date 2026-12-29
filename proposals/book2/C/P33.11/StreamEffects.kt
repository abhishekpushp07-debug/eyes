package studio.render.fx.stream

/** One session elapsed time per revealed cue, shared by both stage layers. */
public object StreamEffects {
    public enum class Cue { LightsDown, WhiteOut, Cut }

    public const val PEAK: Double = 0.8
    public const val MID_GREY: Double = 0.5
    private const val FADE_MS = 1_000L
    private const val RISE_MS = 250L

    /** Linear-light RGB transform for the stage clip. Keep the mark and captions outside. */
    public class Frame internal constructor(
        public val sourceGain: Double,
        public val grey: Double = 0.0,
        public val ended: Boolean = false,
        public val freezeField: Boolean = false,
    ) {
        public fun channel(linear: Double): Double = linear * sourceGain + grey

        public fun mark(live: String, endedLabel: String): String = if (ended) endedLabel else live
    }

    /** One serial owner per opening. Feed only ordered, committed cues and foreground session times. */
    public class Playback {
        private var index = -1
        private var current: Cue? = null
        private var start = 0L
        private var last = 0L
        private var reduced = false
        private var fadeStart = 0L
        private var fade: Frame? = null

        public fun sample(
            ordinal: Int, cue: Cue, atActiveMs: Long, activeMs: Long,
            noFlashes: Boolean, reduceMotion: Boolean = false
        ): Frame? {
            if (ordinal < 0 || ordinal < index || activeMs < last || atActiveMs !in start..activeMs) return null
            val restrict = noFlashes || reduceMotion
            val age = activeMs - atActiveMs
            if (ordinal != index) {
                if (current == Cue.Cut) return null
                index = ordinal
                current = cue
                start = atActiveMs
                reduced = restrict
                fade = null
            } else if (cue != current || atActiveMs != start) {
                return null
            } else if (!reduced && restrict) {
                // Switching envelopes would repeat the rise or bring a black frame back to light.
                if (cue == Cue.WhiteOut && age > 0) {
                    fade = frame(cue, age, false)
                    fadeStart = activeMs
                }
                reduced = true
            }
            last = activeMs
            val from = fade ?: return frame(cue, age, reduced)
            val peak = from.sourceGain + from.grey
            val remaining = FADE_MS - (activeMs - fadeStart).coerceAtMost(FADE_MS)
            val white = minOf(peak, MID_GREY) * remaining / FADE_MS
            val grey = if (peak == 0.0) 0.0 else from.grey / peak * white
            return Frame(white - grey, grey, freezeField = true)
        }
    }

    /** Full and floor use this same transform. The governor can freeze the source field separately. */
    public fun frame(effect: Cue, elapsedMs: Long, noFlashes: Boolean): Frame {
        require(elapsedMs >= 0)
        return when (effect) {
            Cue.LightsDown -> {
                val remaining = FADE_MS - elapsedMs.coerceAtMost(FADE_MS)
                Frame(0.1 + 0.9 * remaining / FADE_MS, freezeField = noFlashes)
            }
            Cue.WhiteOut -> {
                val rise = if (noFlashes) FADE_MS else RISE_MS
                val peak = if (noFlashes) MID_GREY else PEAK
                if (elapsedMs < rise) {
                    val grey = peak * elapsedMs / rise
                    Frame(peak - grey, grey, freezeField = noFlashes)
                } else {
                    val remaining = (rise + FADE_MS - elapsedMs).coerceAtLeast(0L)
                    Frame(0.0, peak * remaining / FADE_MS, freezeField = noFlashes)
                }
            }
            Cue.Cut -> Frame(0.0, ended = true, freezeField = true)
        }
    }
}
