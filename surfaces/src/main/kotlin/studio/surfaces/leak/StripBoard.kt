package studio.surfaces.leak

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.dp
import studio.engine.query.Ledgers
import kotlin.math.roundToInt

/**
 * The strip and his messages under each other, at the foot of the page as in a chat. The strip is measured first, so its
 * place is open in the very frame in which it lies there. Nothing but the strip and what it passes ever moves.
 */
@Composable
internal fun stripBoard(
    messages: List<Ledgers.Version>,
    state: LeakState,
    travel: StripTravel,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = GAP_DP.dp.roundToPx()
        val lap = LAP_DP.dp.roundToPx()
        val column =
            constraints.copy(
                minWidth = NOTHING,
                minHeight = NOTHING,
                maxWidth = (constraints.maxWidth * WIDTH).toInt(),
            )
        val (strip, blocks) = measurables.map { it.measure(column) }.let { it.first() to it.drop(ONE) }
        val content = strip.height + gap + blocks.sumOf { it.height + gap }
        val height = maxOf(content, constraints.minHeight)
        val tops = mutableListOf<Int>()
        var rest = height - content
        var y = rest
        if (state.under == null) y += strip.height + gap
        blocks.forEachIndexed { index, block ->
            if (messages[index] == state.under) {
                rest = y + lap
                y += strip.height + gap
            }
            tops += y
            y += block.height + gap
        }
        val places =
            messages.indices.associate {
                messages[it] to
                    tops[it].toFloat()..(tops[it] + blocks[it].height).toFloat()
            }
        travel.settle(rest.toFloat(), strip.height.toFloat(), places)
        layout(constraints.maxWidth, height) {
            fun Placeable.right() = constraints.maxWidth - width
            blocks.forEachIndexed { index, block -> block.place(block.right(), tops[index]) }
            strip.place(strip.right(), travel.top().roundToInt(), zIndex = ABOVE)
        }
    }
}

private const val WIDTH = 0.86f
private const val GAP_DP = 12

/** The strip comes this much nearer than another message would, so it covers the edge and never the words. */
private const val LAP_DP = 24
private const val NOTHING = 0
private const val ONE = 1
private const val ABOVE = 1f
