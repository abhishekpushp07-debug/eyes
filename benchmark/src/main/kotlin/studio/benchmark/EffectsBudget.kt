package studio.benchmark

import kotlin.math.ceil

internal enum class EffectsBudget(
    private val p95LimitNs: Long,
) {
    FLOOR(FLOOR_LIMIT),
    REFERENCE(REFERENCE_LIMIT),
    ;

    data class Result(
        val onNs: Long,
        val offNs: Long,
        val passes: Boolean,
    ) {
        val differenceNs: Long get() = onNs - offNs
    }

    fun compare(
        enabledNs: LongArray,
        disabledNs: LongArray,
    ): Result? {
        val on = p95(enabledNs) ?: return null
        val off = p95(disabledNs) ?: return null
        return Result(on, off, on <= p95LimitNs && off <= p95LimitNs)
    }

    private fun p95(samples: LongArray): Long? {
        if (samples.isEmpty() || samples.any { it <= ZERO }) return null
        val rank = ceil(P95 * samples.size).toInt()
        return samples.sortedArray()[rank.dec()]
    }
}

private const val ZERO = 0L
private const val P95 = 0.95
private const val FLOOR_LIMIT = 16_600_000L
private const val REFERENCE_LIMIT = 8_300_000L
