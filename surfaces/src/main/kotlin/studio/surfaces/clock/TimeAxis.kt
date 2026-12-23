package studio.surfaces.clock

import kotlin.math.abs
import kotlin.math.ceil

private const val MINUTE = 1L
private const val TEN_MINUTES = 10L
private const val HOUR = 60L
private const val DAY = 1_440L
private const val ORIGIN = 0.0
private const val MERGE_DP = 8.0
private const val TARGET_RADIUS_DP = 24.0
private const val LABEL_DP = 56.0

internal data class AxisCluster<R>(
    val x: Double,
    val rows: List<R>,
)

/** Coordinates are relative to a local origin so pinch and pan never depend on wall time. */
internal data class TimeAxis(
    val firstMinute: Double,
    val span: Double,
    val widthDp: Double,
) {
    init {
        require(firstMinute.isFinite() && span.isFinite() && span > ORIGIN && widthDp.isFinite() && widthDp > ORIGIN)
    }

    val tickMinutes: Long
        get() {
            val minSpacing = span * LABEL_DP / widthDp
            return when {
                minSpacing <= MINUTE -> MINUTE
                minSpacing <= TEN_MINUTES -> TEN_MINUTES
                minSpacing <= HOUR -> HOUR
                else -> DAY * ceil(minSpacing / DAY).toLong()
            }
        }

    fun zoom(
        focusDp: Double,
        factor: Double,
    ): TimeAxis {
        if (!factor.isFinite() || factor <= ORIGIN) return this
        val next = (span / factor).coerceAtLeast(MINUTE.toDouble())
        val offset = focusDp.coerceIn(ORIGIN, widthDp) * (span - next) / widthDp
        return copy(firstMinute = firstMinute + offset, span = next)
    }

    fun pan(shiftDp: Double): TimeAxis = copy(firstMinute = firstMinute - shiftDp * span / widthDp)

    fun position(minute: Long): Double = (minute - firstMinute) * widthDp / span

    fun <R> clusters(events: Map<R, Long>): List<AxisCluster<R>> {
        val clusters = mutableListOf<AxisCluster<R>>()
        var group = mutableListOf<R>()
        for ((row, minute) in events.entries.sortedBy { it.value }) {
            val x = position(minute)
            if (x < ORIGIN || x > widthDp) continue
            val previous = clusters.lastOrNull()
            if (previous == null || x - previous.x >= MERGE_DP) {
                group = mutableListOf()
                clusters.add(AxisCluster(x, group))
            }
            group.add(row)
        }
        return clusters
    }

    fun <R> hit(
        x: Double,
        clusters: List<AxisCluster<R>>,
    ): AxisCluster<R>? = clusters.minByOrNull { abs(x - it.x) }?.takeIf { abs(x - it.x) <= TARGET_RADIUS_DP }

    fun duration(
        interval: LongRange,
        minuteLabel: String,
    ): String = "${interval.last - interval.first} $minuteLabel"
}
