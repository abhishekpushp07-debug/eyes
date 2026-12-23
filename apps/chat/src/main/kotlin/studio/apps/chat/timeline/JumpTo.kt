package studio.apps.chat.timeline

import kotlin.math.abs

private const val MAX_SCREENS = 3L
private const val HALF = 2
private const val ZERO = 0
private const val FULL = 1f
private const val BASE = 0f
private const val PEAK_TINT = 0.32f
private const val FLASH_MS = 450L
private const val HALF_FLASH = 225f
internal const val HIGHLIGHT_MS = 900

internal data class JumpGeometry(
    val distancePx: Long,
    val rowHeight: Int,
    val viewportHeight: Int,
)

internal data class JumpPlan(
    val key: Long,
    val index: Int,
    val scrollOffset: Int,
    val animateScroll: Boolean,
) {
    fun tint(
        rowKey: Long,
        elapsedMs: Long,
    ): Float {
        if (rowKey != key || elapsedMs < ZERO || elapsedMs >= HIGHLIGHT_MS) return BASE
        val phase = (elapsedMs % FLASH_MS) / HALF_FLASH
        return (FULL - abs(phase - FULL)) * PEAK_TINT
    }
}

/** Only revealed content may be a destination. The logger receives no hidden body or query text. */
internal fun <R> Timeline<R>.jumpTo(
    seq: Long,
    geometry: (Int) -> JumpGeometry,
    ignored: () -> Unit,
): JumpPlan? {
    val index = indexOf(seq)
    if (index == null || kind(index) in boundaries) {
        ignored()
        return null
    }
    val metrics = geometry(index)
    if (metrics.viewportHeight <= ZERO || metrics.rowHeight < ZERO) return null
    val near = MAX_SCREENS * metrics.viewportHeight
    return JumpPlan(
        key = seq,
        index = index,
        scrollOffset = (metrics.rowHeight - metrics.viewportHeight) / HALF,
        animateScroll = metrics.distancePx in -near..near,
    )
}

private val boundaries = setOf(RowKind.DATE, RowKind.UNREAD, RowKind.TYPING)
