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

/** Freeze once per artifact. A stable sort keeps the displayed row order at coincident minutes. */
internal class AxisEvents<R>(
    rows: List<R>,
    minute: (R) -> Long,
) {
    private val ordered = rows.map { it to minute(it) }.sortedBy { it.second }
    val first: Long get() = ordered.first().second
    val last: Long get() = ordered.last().second
    val size: Int get() = ordered.size

    operator fun get(index: Int): Pair<R, Long> = ordered[index]

    fun lowerBound(minute: Double): Int {
        var start = FIRST
        var end = size
        while (start < end) {
            val middle = (start + end) ushr HALF_SHIFT
            if (ordered[middle].second < minute) start = middle.inc() else end = middle
        }
        return start
    }

    private companion object {
        const val FIRST = 0
        const val HALF_SHIFT = 1
    }
}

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

    fun <R> clusters(events: AxisEvents<R>): List<AxisCluster<R>> {
        val clusters = mutableListOf<AxisCluster<R>>()
        var group = mutableListOf<R>()
        for (index in events.lowerBound(firstMinute) until events.size) {
            val (row, minute) = events[index]
            val x = position(minute)
            if (x > widthDp) break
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
        start: Long,
        end: Long,
        minuteLabel: String,
    ): String = "${abs(end - start)} $minuteLabel"
}
