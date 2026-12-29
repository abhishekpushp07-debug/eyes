package studio.surfaces.timeline

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

/** Each thread hangs from its name. Whoever has no thread now waits in the row above, one touch away. */
@Composable
internal fun nightHeads(
    view: NightView,
    columns: NightColumns,
    modifier: Modifier = Modifier,
) {
    val shown = view.shown(columns.count)
    val lanes = view.night.lanes
    Column(modifier.fillMaxWidth()) {
        if (lanes.size > shown.size) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Studio.dimens.space8)) {
                for (lane in lanes) {
                    if (lane.id !in shown) {
                        Pressable({ view.choose(lane.id, columns.count) }) {
                            Text(
                                lane.name,
                                Modifier.padding(horizontal = Studio.dimens.space8),
                                Studio.type.label,
                                Studio.colors.onSurfaceLow,
                                maxLines = ONE_LINE,
                            )
                        }
                    }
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

private const val HANGS = 4.0
private const val ONE_LINE = 1
