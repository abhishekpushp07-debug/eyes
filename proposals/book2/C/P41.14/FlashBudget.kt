package studio.render.fx.safety

import studio.render.fx.stream.StreamEffects
import studio.render.fx.stream.StreamEffects.Cue
import studio.render.fx.stream.StreamEffects.Frame

/** Full-stage worst case. Grade applies to the outer 30%. Geometric effects need a strip audit. */
internal enum class FlashBudget(val areaPercent: Int, val changePercent: Int, val excursions: Int) {
    Grade(30, 38, 1), Depth(100, 10, 0), Glitch(100, 10, 0), Shake(100, 10, 0),
    LightsDown(100, 90, 1), WhiteOut(100, 100, 3), Cut(100, 100, 1)
}

/** Keep the Book 1 motion veto. A fault fade is a separate, static-target opacity treatment. */
internal class FlashPolicy(val reducedMotion: Boolean, reduceFlashes: Boolean? = null) {
    val noFlashes = reduceFlashes ?: reducedMotion
    val shake = !reducedMotion && !noFlashes
    val glitch = !reducedMotion && !noFlashes

    /** Keep this playback with the session path, even when the view or current settings are replaced. */
    fun stage(playback: StreamEffects.Playback, ordinal: Int, cue: Cue, atActiveMs: Long, activeMs: Long) =
        playback.sample(ordinal, cue, atActiveMs, activeMs, noFlashes, reducedMotion)

    /** Dim the stationary signal to 90% and restore it over two seconds after an admitted cue. */
    fun signalGain(elapsedMs: Long): Double {
        require(elapsedMs >= 0)
        if (!noFlashes) return 1.0
        val time = elapsedMs.coerceAtMost(2000L)
        return 1.0 - minOf(time, 2000L - time) / 10000.0
    }
}

/** One stage per opening. Draw shown before the first cue and share each accepted frame across both views. */
internal class FlashStage(opening: FlashPolicy) {
    private val playback = StreamEffects.Playback()
    private val restricted = opening.noFlashes || opening.reducedMotion
    var shown = Frame(if (restricted) StreamEffects.MID_GREY else 1.0, freezeField = restricted)
        private set
    private var entry = shown
    private var index = -1
    private var peak = 1.0

    fun sample(policy: FlashPolicy, ordinal: Int, cue: Cue, atActiveMs: Long, activeMs: Long): Frame? {
        val frame = policy.stage(playback, ordinal, cue, atActiveMs, activeMs) ?: return null
        if (index != ordinal) {
            index = ordinal
            entry = shown
            peak = if (frame.freezeField) StreamEffects.MID_GREY else StreamEffects.PEAK
        }
        // Fade from the last displayed transform, including any completed or interrupted dim.
        shown = when (cue) {
            Cue.Cut -> frame
            Cue.LightsDown -> Frame(entry.sourceGain * frame.sourceGain, entry.grey * frame.sourceGain,
                freezeField = frame.freezeField)
            Cue.WhiteOut -> {
                val weight = frame.sourceGain / maxOf(peak, entry.sourceGain + entry.grey)
                Frame(entry.sourceGain * weight, entry.grey * weight + frame.grey, freezeField = frame.freezeField)
            }
        }
        return shown
    }
}
