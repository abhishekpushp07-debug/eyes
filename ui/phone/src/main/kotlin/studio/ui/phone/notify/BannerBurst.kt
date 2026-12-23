package studio.ui.phone.notify

import studio.kernel.Split

private const val CADENCE_MS = 350L
private const val VISIBLE_ROWS = 3
private const val TOP = 0
private const val FULL = 1f
private const val SHRINK = 0.04f
private val quotes = Regex("\"([^\"]+)\"")

internal data class BurstLine(
    val index: Int,
    val text: String,
    val scale: Float,
)

internal class BannerBurst(
    text: String,
) {
    private val lines =
        Split.outsideQuotes(text).value.flatMap { part ->
            quotes.findAll(part).map { it.groupValues.last() }.filterNot { it.isBlank() }
        }

    val collapseAtMs: Long get() = lines.size * CADENCE_MS

    fun visible(elapsedMs: Long): List<BurstLine> {
        if (elapsedMs < TOP || elapsedMs >= collapseAtMs) return emptyList()
        val newest = (elapsedMs / CADENCE_MS).toInt()
        return List(minOf(VISIBLE_ROWS, newest.inc())) { depth ->
            val index = newest - depth
            BurstLine(index, lines[index], FULL - SHRINK * depth)
        }
    }

    /** Count only newly crossed arrival boundaries, including frame skips. */
    fun ticks(
        previousMs: Long,
        elapsedMs: Long,
    ): Int = (arrivalsThrough(elapsedMs) - arrivalsThrough(previousMs)).coerceAtLeast(TOP)

    private fun arrivalsThrough(ms: Long): Int =
        when {
            ms < TOP -> TOP
            ms >= collapseAtMs -> lines.size
            else -> (ms / CADENCE_MS).toInt().inc()
        }
}
