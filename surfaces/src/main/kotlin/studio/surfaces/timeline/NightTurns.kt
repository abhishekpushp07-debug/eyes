package studio.surfaces.timeline

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.roundToInt

/** The clocks he has put right, and the one that is under his hand. */
@Stable
internal class NightTurns(
    night: Night,
    turned: Set<String> = emptySet(),
) {
    private val older = StrandMemory()
    private val newer = StrandMemory()

    /** The night as it rests. While a clock turns this is the time he let it go to, or the one it came from. */
    var plan by mutableStateOf(NightPlan(night, turned.intersect(night.dials.mapTo(mutableSetOf(), NightDial::id))))
        private set
    var turning by mutableStateOf<Turning?>(null)
        private set

    /** From the time that is printed, 0, to the one he was told, 1. Read only while drawing. */
    var part by mutableDoubleStateOf(PRINTED)
        private set

    /** Where he holds the clock, in dp from the left end of its handle. */
    var finger by mutableStateOf<Float?>(null)

    fun isRight(dial: String): Boolean = dial in plan.turned

    /** Where the hand of this clock stands between its two times. */
    fun hand(dial: String): Double = if (turning?.dial == dial) part else rests(dial)

    /** How many minutes it is turned, as they run beside his finger. */
    fun minutes(dial: NightDial): Int = (hand(dial.id) * abs(dial.offset)).roundToInt()

    /** How far the hand of its dial leans from the top, in degrees. Seven minutes fast lean to the left once it is right. */
    fun lean(dial: NightDial): Double = hand(dial.id) * dial.offset * DEGREES

    private fun rests(dial: String): Double = if (isRight(dial)) FULL else PRINTED

    /** One clock at a time. A hand that takes it on its way finds it where it is. */
    fun take(dial: String) {
        if (turning?.dial == dial) return
        part = rests(dial)
        turning = Turning(dial, planOf(plan.turned - dial), planOf(plan.turned + dial))
    }

    private fun planOf(turned: Set<String>): NightPlan =
        if (turned == plan.turned) plan else NightPlan(plan.night, turned)

    fun turn(by: Double) {
        part = (part + by).coerceIn(PRINTED, FULL)
    }

    /** It rests only at the two times he has read: at the true one when [right], else at the printed one. */
    fun choose(right: Boolean) {
        val way = turning ?: return
        plan = if (right) way.to else way.from
    }

    /** Goes the rest of the way. */
    suspend fun rest(still: Boolean) {
        val end = rests((turning ?: return).dial)
        if (!still) {
            val time = tween<Float>((NightGlide.GLIDES * abs(end - part)).toInt(), easing = FastOutSlowInEasing)
            animate(part.toFloat(), end.toFloat(), animationSpec = time) { now, _ -> part = now.toDouble() }
        }
        lie()
    }

    /** It is there. */
    fun lie() {
        part = rests((turning ?: return).dial)
        turning = null
    }

    /** The lane [strand] of [strands] with the words of what he holds, as both are in this frame. */
    fun hung(
        strands: Strands,
        strand: Strand,
        held: List<Thing>,
    ): HungStrand {
        val way = turning ?: return HungStrand(strand, strands.speaking(strand, held))
        val index = strands.lanes.indexOf(strand)
        val (old, new) =
            listOf(older to way.from, newer to way.to).map { (memory, plan) ->
                val laid = memory.at(plan, strands.scale, strands.words)
                val lane = laid.lanes[index]
                HungStrand(lane, laid.speaking(lane, held.map(plan::again)))
            }
        return way.hung(old, new, part, strands.scale)
    }

    fun now(mark: SilenceMark): SilenceMark = turning?.mark(mark, part) ?: mark

    /** The same thing on the strand that is drawn now. */
    fun now(thing: Thing): Thing = turning?.to?.again(thing) ?: thing

    private companion object {
        const val PRINTED = 0.0
        const val DEGREES = 6.0
    }
}
