package studio.media.bed

import studio.media.audio.AudioEngine
import studio.media.audio.Bus
import studio.media.audio.normalizedGain

/** Owned by the title's audio writer. All looping and crossfades stay in BedPlayer. */
internal class PlaceBeds(
    private val engine: AudioEngine,
    private val fadeMs: Int,
    initial: Mix,
) {
    /** The current underlying bed, settings-adjusted ambient gain and smoothed tension layer gain. */
    data class Mix(val bed: String?, val ambientGain: Float, val tensionGain: Float)

    private var applied = initial
    private var target = initial
    private var ambientSetting = initial.ambientGain
    private var paused = false

    /** Supply the underlying mix even when a place overrides it. Null restores that mix. */
    fun update(base: Mix, placeBed: String?, away: Boolean) {
        val quieter = away && placeBed != null
        val ambient = base.ambientGain.normalizedGain()
        target = Mix(
            placeBed ?: base.bed,
            ambient * if (quieter) AWAY_GAIN else 1f,
            base.tensionGain.normalizedGain().coerceAtMost(if (quieter) BELOW_PEAK else 1f),
        )
        // applyVolumes retargets the ramp. Correct it before the mixer's first resume tick.
        if (ambient != ambientSetting) {
            engine.setBusGain(Bus.AMBIENT, target.ambientGain)
            ambientSetting = ambient
            applied = applied.copy(ambientGain = target.ambientGain)
        }
        if (!paused) apply()
    }

    /** The existing focus owner suspends the engine and resumes it before clearing this flag. */
    fun setPaused(value: Boolean) {
        paused = value
        if (!value) apply()
    }

    private fun apply() {
        val next = target
        if (next.ambientGain != applied.ambientGain) engine.setBusGain(Bus.AMBIENT, next.ambientGain)
        if (next.tensionGain != applied.tensionGain) engine.tension(next.tensionGain)
        if (next.bed != applied.bed) engine.bed(next.bed, fadeMs.coerceAtLeast(0))
        applied = next
    }

    private companion object {
        const val AWAY_GAIN = 0.5f
        // P23.06 starts PEAK at 0.75. Apply its curve just below that threshold to audio only.
        val BELOW_PEAK = ((Math.nextDown(0.75f) - 0.15f) / 0.85f).let { it * it }
    }
}
