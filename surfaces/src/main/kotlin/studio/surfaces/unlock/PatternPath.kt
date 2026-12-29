package studio.surfaces.unlock

import kotlin.math.hypot

/** One stretch of a finger on the grid, in cells: the first dot is centred on (0.5, 0.5). */
internal class Stroke(
    private val fromX: Float,
    private val fromY: Float,
    private val toX: Float,
    private val toY: Float,
) {
    /**
     * Dots under the stretch in the order the finger met them. A slow screen reports a fast finger every second dot,
     * so the way between two reports counts and not only where they were taken.
     */
    fun dots(): List<Int> =
        (FIRST..LAST)
            .mapNotNull { dot -> meeting(dot)?.let { dot to it } }
            .sortedBy { it.second }
            .map { it.first }

    private fun meeting(dot: Int): Float? {
        val (row, column) = PadState.cell(dot)
        val x = column + CENTRE - fromX
        val y = row + CENTRE - fromY
        val wayX = toX - fromX
        val wayY = toY - fromY
        val length = wayX * wayX + wayY * wayY
        val along = if (length == START) START else ((x * wayX + y * wayY) / length).coerceIn(START, END)
        return along.takeIf { hypot(x - along * wayX, y - along * wayY) <= REACH }
    }

    private companion object {
        const val FIRST = 1
        const val LAST = PadState.SIDE * PadState.SIDE
        const val CENTRE = 0.5f
        const val START = 0f
        const val END = 1f

        /** Smaller than half a cell: the finger can pass between two dots on its way to a third. */
        const val REACH = 0.3f
    }
}

internal fun PadState.follow(stroke: Stroke): PadState = stroke.dots().fold(this, PadState::press)
