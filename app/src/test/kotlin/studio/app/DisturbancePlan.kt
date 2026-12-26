package studio.app

import studio.kernel.Rng

private const val INTERRUPTION_COUNT = 40
private const val FIRST_OFFSET = 0

internal enum class Disturbance { RECREATE, ROTATE, HALF_WIDTH, FONT_SCALE, THEME, BACKGROUND_HOUR }

internal enum class Breakpoint { TYPING, SHEET, PICKER, HOLD, PARTIAL_PAGE, VIEWER, SEND_RECEIPT }

/** Use observed offsets in a reference trace. Each mandatory state must actually be reachable. */
internal fun disturbancePlan(
    seed: Long,
    checkpoints: Map<Int, Breakpoint?>,
): Map<Int, Disturbance> {
    require(checkpoints.size >= INTERRUPTION_COUNT && checkpoints.keys.all { it >= FIRST_OFFSET })
    val rng = Rng(seed)
    val (points, cursor) = rng.shuffled(checkpoints.keys.sorted())
    val selected = mutableSetOf<Int>()
    for (kind in Breakpoint.entries) {
        val point = requireNotNull(points.firstOrNull { checkpoints[it] == kind }) { "Missing checkpoint $kind" }
        selected += point
    }
    for (point in points) {
        if (selected.size == INTERRUPTION_COUNT) break
        selected += point
    }
    val kinds = Disturbance.entries
    val (order, _) = cursor.shuffled(List(INTERRUPTION_COUNT) { kinds[it % kinds.size] })
    return selected.sorted().zip(order).toMap()
}

// Keep the original random plan. A named checkpoint cannot consume an ordinary input position.
internal fun Map<Int, Disturbance>.canRestoreBeforeNotice(
    index: Int,
    played: Int,
    inputCount: Int,
    checked: Set<Int>,
): Boolean =
    index == played && index in FIRST_OFFSET until inputCount && index !in checked &&
        this[index] == Disturbance.RECREATE
