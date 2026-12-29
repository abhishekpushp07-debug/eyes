package studio.surfaces.timeline

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.script.model.story.LaneId

/** What the hand has done to the night: how close it looks, whose threads hang there, which clocks are turned. */
@Stable
internal class NightView(
    val night: Night,
) {
    private val memory = StrandMemory()
    var axis by mutableStateOf<LaneAxis?>(null)
        private set
    var turned by mutableStateOf(emptySet<String>())
        private set
    var chosen by mutableStateOf(night.lanes.map(NightLane::id))
        private set
    private val since = chosen.toMutableList()
    val plan by derivedStateOf { NightPlan(night, turned) }

    /** Called when the screen is measured. The minute in the middle stays where it is when the height changes. */
    fun resize(height: Double) {
        val (first, last) = night.ends ?: return
        val reach = NightReach(first, last, height)
        val old = axis
        axis = if (old == null) LaneAxis.whole(reach) else old.within(reach)
    }

    fun look(at: LaneAxis) {
        axis = at
    }

    fun strands(
        axis: LaneAxis,
        words: WordRoom,
    ): Strands = memory.at(plan, axis.scale, words)

    /** Milliseconds since the new things began to fall. Read only while drawing. */
    var elapsed by mutableDoubleStateOf(TOGETHER)
    private var arrival by mutableStateOf<Arrival?>(null)

    fun arrive(fresh: (Thing) -> Boolean) {
        arrival = Arrival(plan, fresh)
        elapsed = START
    }

    /** The strand as it is in this frame. [edge] is the upper edge of the screen in the heights of the strands. */
    fun moving(
        strand: Strand,
        edge: Double,
    ): Strand = arrival?.takeIf { elapsed < TOGETHER }?.let { strand.falling(it, elapsed, edge) } ?: strand

    /** The first [fitting] of the chosen names have a thread. */
    fun shown(fitting: Int): List<LaneId> = chosen.take(fitting)

    /** A name from the row above takes the place of the thread that has hung there longest. */
    fun choose(
        lane: LaneId,
        fitting: Int,
    ) {
        val shown = shown(fitting)
        if (lane in shown) return
        val leaves = since.first { it in shown }
        since.remove(lane)
        since.add(lane)
        chosen =
            chosen.map {
                if (it == leaves) {
                    lane
                } else if (it == lane) {
                    leaves
                } else {
                    it
                }
            }
    }

    private companion object {
        const val START = 0.0
    }
}
