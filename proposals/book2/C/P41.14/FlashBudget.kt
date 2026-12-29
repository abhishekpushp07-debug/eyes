package studio.render.fx.safety

import studio.render.fx.stream.StreamEffects
import studio.render.fx.stream.StreamEffects.Cue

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
