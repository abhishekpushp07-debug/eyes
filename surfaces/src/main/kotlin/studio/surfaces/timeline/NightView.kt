package studio.surfaces.timeline

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import studio.script.model.story.LaneId
import kotlin.math.abs

/** What the hand has done to the night: how close it looks, whose threads hang there, which clocks are turned. */
@Stable
internal class NightView(
    val night: Night,
) {
    private val memory = StrandMemory()
    val marks = NightMarks()
    val peek = FactPeek()
    var axis by mutableStateOf<LaneAxis?>(null)
        private set
    var chosen by mutableStateOf(night.lanes.map(NightLane::id))
        private set
    private val since = chosen.toMutableList()
    val turns = NightTurns(night)
    val plan: NightPlan get() = turns.plan

    /** Called when the screen is measured. The minute in the middle stays where it is when the height changes. */
    fun resize(height: Double) {
        val (first, last) = night.ends ?: return
        val old = axis
        val reach = NightReach(first, last, height, old?.reach?.foot ?: START)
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
    var arrival by mutableStateOf<Arrival?>(null)
        private set

    fun arrive(fresh: (Thing) -> Boolean) {
        arrival = Arrival(plan, fresh)
        elapsed = START
    }

    /** His hand is on this clock. A bracket stays when it can go with the marks. */
    fun take(dial: NightDial) {
        arrival = null
        turns.take(dial.id)
        keep(plan)
    }

    /** What he holds is of the night [since] when it was marked. Only what this night has too stays in his hand. */
    fun keep(since: NightPlan) {
        if (since !== plan) marks.again(plan)
        val (turning, mark) = (turns.turning ?: return) to (marks.silence ?: return)
        if (turning.mark(mark, FULL) == null) marks.touch(Touched.Empty)
    }

    /** Lets the clock go to its true time or to the printed one. True when that is not where it came from. */
    fun choose(right: Boolean): Boolean {
        val before = plan
        turns.choose(right)
        if (plan === before) return false
        keep(before)
        return true
    }

    /** The strand and its words as they are in this frame. [edge] is the upper edge of the screen in the heights of the strands. */
    fun hung(
        strands: Strands,
        strand: Strand,
        edge: Double,
    ): HungStrand {
        val hung = turns.hung(strands, strand, marks.holding.asked)
        val falls = arrival?.takeIf { elapsed < TOGETHER } ?: return hung
        return HungStrand(strand.falling(falls, elapsed, edge), hung.captions)
    }

    /** The first [fitting] of the chosen names have a thread. */
    fun shown(fitting: Int): List<LaneId> = chosen.take(fitting)

    /** In the order in which they hang beside each other, so that the left slip belongs to the left ring. */
    fun abreast(things: List<Thing>): List<Thing> =
        things.sortedWith(compareBy({ chosen.indexOf(it.fact.lane) }, Thing::from, Thing::index))

    /** The hand is at this thread now. */
    fun use(lane: LaneId) {
        since.remove(lane)
        since.add(lane)
    }

    /** A name from the row above takes the place of the thread that was used least lately. Its things fall down it. */
    fun choose(
        lane: LaneId,
        fitting: Int,
    ) {
        val shown = shown(fitting)
        if (lane in shown) return
        val leaves = since.first { it in shown }
        use(lane)
        val swap = mapOf(leaves to lane, lane to leaves)
        chosen = chosen.map { swap[it] ?: it }
        if (marks.silence?.lane == leaves) marks.touch(Touched.Empty)
        val fresh = plan.lanes.first { it.lane.id == lane }.things
        arrive(fresh::contains)
    }

    /** Lets the new things fall. */
    suspend fun fall(still: Boolean) {
        if (arrival == null) return
        val start = withFrameNanos { it }
        while (elapsed < TOGETHER) withFrameNanos { elapsed = if (still) TOGETHER else (it - start) / MILLI }
        arrival = null
    }

    /** What lies at [x], [y] of the canvas in dp. A thread is as wide as a finger, the words stand beside it. */
    fun under(
        x: Double,
        y: Double,
        desk: NightDesk,
    ): Touched {
        val axis = axis ?: return Touched.Empty
        val lanes = shown(desk.columns.count)
        val column = lanes.indices.minByOrNull { abs(desk.columns.thread(it) - x) }
        val onThread = column != null && abs(desk.columns.thread(column) - x) <= FINGER * HALF
        val lane = lanes.getOrNull((if (onThread) column else desk.columns.column(x)) ?: return Touched.Empty)
        val strands = strands(axis, desk.room)
        val strand = strands.lanes.firstOrNull { it.lane.lane.id == lane } ?: return Touched.Empty
        val height = y + strands.height(axis.top)
        return when {
            onThread -> strands.touched(strand, height)

            // Its words have stepped back for the bracket.
            marks.silence?.lane == lane -> Touched.Empty

            else -> strands.spoken(strand, marks.holding.asked, height)
        }
    }

    private companion object {
        const val START = 0.0
        const val HALF = 0.5
        const val MILLI = 1_000_000.0
    }
}
