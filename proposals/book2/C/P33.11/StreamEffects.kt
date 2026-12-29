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
    ) {
        public fun channel(linear: Double): Double = linear * sourceGain + grey

        public fun mark(live: String, endedLabel: String): String = if (ended) endedLabel else live
    }

    /** Full and floor use this same transform. The governor can freeze the source field separately. */
    public fun frame(effect: Cue, elapsedMs: Long, noFlashes: Boolean): Frame {
        require(elapsedMs >= 0)
        return when (effect) {
            Cue.LightsDown -> {
                val remaining = FADE_MS - elapsedMs.coerceAtMost(FADE_MS)
                Frame(0.1 + 0.9 * remaining / FADE_MS)
            }
            Cue.WhiteOut -> {
                val rise = if (noFlashes) FADE_MS else RISE_MS
                val peak = if (noFlashes) MID_GREY else PEAK
                if (elapsedMs < rise) {
                    val grey = peak * elapsedMs / rise
                    Frame(peak - grey, grey)
                } else {
                    val remaining = (rise + FADE_MS - elapsedMs).coerceAtLeast(0L)
                    Frame(0.0, peak * remaining / FADE_MS)
                }
            }
            Cue.Cut -> Frame(0.0, ended = true)
        }
    }
}
