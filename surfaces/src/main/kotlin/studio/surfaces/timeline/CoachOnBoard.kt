package studio.surfaces.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.first
import studio.script.model.story.LaneId
import studio.ui.kit.Studio

/** Shows him the touch once the night has fallen into place. His own finger ends it. */
@Composable
internal fun coachOnBoard(
    view: NightView,
    desk: NightDesk,
    coach: NightCoach,
) {
    val still = Studio.reduceMotion
    var hint by remember(view) { mutableStateOf<NightHint?>(null) }
    LaunchedEffect(view, coach) {
        snapshotFlow { view.arrival == null && view.axis != null }.first { it }
        hint = coach.open(view.bare(desk.columns.count), still)
        snapshotFlow { view.marks.pressed }.first { it }
        hint = null
    }
    val density = LocalDensity.current.density
    nightHint(hint, { lane, minute -> view.spot(lane, minute, desk) * density }, { hint = null })
}

/** The silences he can see from end to end. */
private fun NightView.bare(fitting: Int): List<BareStretch> {
    val axis = axis ?: return emptyList()
    val shown = shown(fitting)
    return plan.lanes
        .filter { it.lane.id in shown }
        .flatMap { lane -> lane.silences.map { lane.lane.id to it.gap } }
        .map { (lane, gap) -> BareStretch(lane, gap.at.minutes, gap.until.minutes, gap.minutes * axis.scale) }
        .filter { axis.y(it.from) >= TOP && axis.y(it.to) <= axis.reach.height }
}

/** In dp from the upper left corner of the threads. */
private fun NightView.spot(
    lane: LaneId,
    minute: Double,
    desk: NightDesk,
): Offset {
    val shown = shown(desk.columns.count)
    val axis = axis
    return if (lane !in shown ||
        axis == null
    ) {
        Offset.Zero
    } else {
        Offset(desk.columns.thread(shown.indexOf(lane)).toFloat(), axis.y(minute).toFloat())
    }
}

private const val TOP = 0.0
