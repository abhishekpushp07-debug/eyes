package studio.render.fx.depth

import kotlin.math.abs

/** Prepare once per map. Frame policy can change without rescanning or allocating. */
internal class DepthTuning private constructor(
    private val width: Int,
    private val height: Int,
    private val masked: ByteArray,
    val amplitude: Float,
) {
    val enabled: Boolean get() = amplitude > 0f

    fun frame(
        lowTier: Boolean,
        governorAllowsDepth: Boolean,
        hotspotQuestion: Boolean,
        reduceMotion: Boolean,
    ): DepthTuning =
        if (lowTier || !governorAllowsDepth || hotspotQuestion || reduceMotion) OFF else this

    /** Multiply both components of the bounded shader shift by this factor. Map UV includes the crop. */
    fun factor(u: Float, v: Float, mapU: Float = u, mapV: Float = v): Float {
        if (!enabled || u !in 0f..1f || v !in 0f..1f || mapU !in 0f..1f || mapV !in 0f..1f) return 0f
        val edge = minOf(minOf(u, 1f - u), minOf(v, 1f - v))
        val t = (edge / MARGIN).coerceAtMost(1f)
        val fade = t * t * (3f - 2f * t)
        val x = (mapU * width - 0.5f).coerceIn(0f, width - 1f)
        val y = (mapV * height - 0.5f).coerceIn(0f, height - 1f)
        val left = x.toInt()
        val top = y.toInt()
        val right = minOf(left + 1, width - 1)
        val bottom = minOf(top + 1, height - 1)
        val a = row(top, left, right, x - left)
        val b = row(bottom, left, right, x - left)
        return amplitude * fade * ((a + (b - a) * (y - top)) / 255f)
    }

    private fun row(y: Int, left: Int, right: Int, fraction: Float): Float {
        val a = masked[y * width + left].toInt() and 255
        val b = masked[y * width + right].toInt() and 255
        return a + (b - a) * fraction
    }

    companion object {
        private const val MAX_REDUCTION = 0.75f
        private const val MARGIN = 0.05f
        private const val MASK_STEP = 64
        private val OFF = DepthTuning(0, 0, ByteArray(0), 0f)

        /** P36.07 retained map, unsigned 8-bit samples in row order and resolved strength. */
        fun prepare(width: Int, height: Int, samples: ByteArray?, strength: Float): DepthTuning {
            if (width !in 1..1024 || height !in 1..1024 || samples == null ||
                samples.size != width * height || strength !in 0f..1f || strength == 0f
            ) return OFF
            val masked = ByteArray(samples.size)
            var peak = 0
            for (i in samples.indices) {
                val d = samples[i].toInt() and 255
                val x = i % width
                var gradient = 0
                if (x > 0) gradient = abs(d - (samples[i - 1].toInt() and 255))
                if (x + 1 < width) gradient = maxOf(gradient, abs(d - (samples[i + 1].toInt() and 255)))
                if (i >= width) gradient = maxOf(gradient, abs(d - (samples[i - width].toInt() and 255)))
                if (i + width < samples.size) gradient = maxOf(gradient, abs(d - (samples[i + width].toInt() and 255)))
                peak = maxOf(peak, gradient)
                // Mask both sides before filtering so an interpolated sample cannot reopen the seam.
                val keep = (MASK_STEP - gradient).coerceAtLeast(0)
                masked[i] = ((d * keep + MASK_STEP / 2) / MASK_STEP).toByte()
            }
            if (peak == 0) return OFF
            return DepthTuning(width, height, masked, strength * (1f - MAX_REDUCTION * peak / 255f))
        }
    }
}
