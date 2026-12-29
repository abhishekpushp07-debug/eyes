package studio.surfaces.timeline

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

/** Each thread hangs from its name. Whoever has no thread now waits in the row above, one touch away. */
@Composable
internal fun nightHeads(
    view: NightView,
    desk: NightDesk,
    modifier: Modifier = Modifier,
) {
    val columns = desk.columns
    val shown = view.shown(columns.count)
    val lanes = view.night.lanes
    Column(modifier.fillMaxWidth()) {
        if (lanes.size > shown.size) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Studio.dimens.space8)) {
                for (lane in lanes) {
                    if (lane.id !in shown) waiting(lane, desk.style) { view.choose(lane.id, columns.count) }
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = Studio.dimens.space4)) {
            shown.forEachIndexed { column, id ->
                val left = columns.thread(column) - HANGS
                Text(
                    lanes.first { it.id == id }.name,
                    Modifier.offset(left.dp).width((columns.each - HANGS).dp),
                    Studio.type.label,
                    Studio.colors.onSurfaceHigh,
                    maxLines = ONE_LINE,
                )
            }
        }
    }
}

/** A thread rolled up: its name, and under it as much of it as shows, with the first bead. A touch pulls it down. */
@Composable
private fun waiting(
    lane: NightLane,
    style: NightStyle,
    pull: () -> Unit,
) {
    Pressable(pull) {
        Column(Modifier.padding(horizontal = Studio.dimens.space8), horizontalAlignment = Alignment.Start) {
            Text(lane.name, style = Studio.type.label, color = Studio.colors.onSurfaceLow, maxLines = ONE_LINE)
            Canvas(Modifier.size((BEAD_WIDE + BEAD_WIDE).dp, STUB.dp)) {
                val x = BEAD_WIDE.dp.toPx()
                val fading = Brush.verticalGradient(HALF_WAY to style.quiet, ALL to Color.Transparent)
                drawLine(fading, Offset(x, NOTHING), Offset(x, size.height), (HAIR + HAIR).dp.toPx())
                drawCircle(style.inks.ink, BEAD_WIDE.dp.toPx(), Offset(x, BEAD_AT.dp.toPx()))
            }
        }
    }
}

private const val HANGS = 4.0
private const val ONE_LINE = 1
private const val STUB = 14
private const val BEAD_WIDE = 3.5f
private const val BEAD_AT = 4f
private const val HALF_WAY = 0.5f
private const val ALL = 1f
private const val NOTHING = 0f
