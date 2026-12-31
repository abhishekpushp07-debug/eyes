package studio.surfaces.timeline

import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.query.Timelines
import studio.script.model.story.LaneId

/**
 * How his hand lies on this night, for the save of the title. A thing goes by its [sign], so one that he keeps or lets go
 * of moves no other. [turned] are all his clocks, also those of a night that is not open.
 */
internal fun NightView.hand(
    turned: Set<String>,
    asList: Boolean?,
): Timelines.Hand? {
    val first = night.ends?.first ?: return null
    // Where he looks goes along with the rest: a night that is only pulled asks nobody to write.
    val near = Snapshot.withoutReadObservation { axis }?.takeUnless(LaneAxis::isWhole)
    val silence = marks.silence?.quiet
    return Timelines.Hand(
        at = near?.run { minute(reach.height * HALF) } ?: first,
        scale = near?.scale,
        turned = turned.toPersistentSet(),
        threads = chosen.map(LaneId::value).toPersistentList(),
        held =
            (silence?.run { listOf(after, before) } ?: marks.holding.things).map { it.fact.sign }.toPersistentList(),
        silent = silence != null,
        asList = asList,
    )
}

/** The night in which this minute lies, or the nearest one. */
internal fun List<Night>.near(minute: Double): Night? =
    minByOrNull { night -> night.ends?.let { (first, last) -> maxOf(first - minute, minute - last) } ?: NOWHERE }

/** What he has let go of since is not in his hand. */
internal fun NightView.restore(left: Timelines.Hand) {
    val (first, last) = night.ends ?: return
    hang(left.threads.map(::LaneId))
    left.scale?.let { look(LaneAxis(NightReach(first, last, height = SMALL), left.at - HALF * SMALL / it, it)) }
    val held = left.held.mapNotNull { sign -> plan.things.firstOrNull { it.fact.sign == sign } }
    if (!left.silent) {
        marks.restore(null to Holding(held))
        if (held.isNotEmpty()) peek.lie(marks.holding)
    } else if (held.size == ENDS) {
        val (after, before) = held
        val quiet = plan.between(after, before) ?: return fill(after, before)
        marks.restore(SilenceMark(quiet.gap.lane, quiet, (after.to + before.from) * HALF) to Holding())
    }
}

/**
 * Something stands now between these two, where he had marked that nothing does: in the middle of it, over one end, or over
 * all of it. It falls there and lies in his hand. What may only have been there is named when nothing else is.
 */
internal fun NightView.fill(
    after: Thing,
    before: Thing,
) {
    val others =
        plan.lanes
            .first { after in it.things }
            .things
            .filter { it !== after && it !== before }
    val came =
        others
            .filter { it.from < before.from && it.to > after.to }
            .ifEmpty { others.filter { it.from - it.fact.about < before.from && it.to + it.fact.about > after.to } }
    if (came.isEmpty()) return
    marks.restore(null to (came.singleOrNull()?.let { Holding(listOf(it)) } ?: Holding(several = came)))
    filled = Math.rint(before.from - after.to).toInt() to marks.holding
    arrive(came::contains)
}

private const val ENDS = 2
private const val HALF = 0.5
private const val SMALL = 1.0
private const val NOWHERE = Double.MAX_VALUE
