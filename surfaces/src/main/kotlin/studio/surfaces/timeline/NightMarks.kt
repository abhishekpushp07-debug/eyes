package studio.surfaces.timeline

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos

/** What the hand holds at this moment: a silence between its two ends, or one or two things. Never both kinds. */
@Stable
internal class NightMarks {
    var silence by mutableStateOf<SilenceMark?>(null)
        private set

    /** Milliseconds since the bracket left the finger. Read only while drawing. */
    var grown by mutableDoubleStateOf(SilenceMark.DONE)

    /** The finger still lies on the glass, so the number stands clear of it. */
    var pressed by mutableStateOf(false)
    var holding by mutableStateOf(Holding())
        private set

    /** What he holds once his finger is off the glass. While it lies there it may still turn out to scroll. */
    val resting: Holding? get() = if (pressed) null else holding

    fun touch(touched: Touched) {
        silence = null
        holding = holding.touch(touched)
    }

    fun take(thing: Thing) {
        holding = holding.take(thing)
    }

    /** Shows where it says that this clock is wrong, or puts that away. A bracket may stay: it is what he turns it for. */
    fun tell(dial: NightDial) {
        if (dial.told.isEmpty()) return
        holding = if (holding.dial == dial) Holding() else Holding(dial = dial)
    }

    /** A clock has moved what he holds. A bracket goes when its two things are no neighbours any more. */
    fun again(plan: NightPlan) {
        silence = silence?.let { mark -> plan.again(mark.quiet)?.let(mark::now) }
        holding = holding.again(plan)
    }

    /** Something new has come into the night of [before]. What is still there stays in his hand. */
    fun stay(
        before: NightMarks,
        plan: NightPlan,
    ) {
        silence = before.silence?.let { mark -> plan.of(mark.quiet)?.let(mark::now) }
        holding = before.holding.within(plan)
    }

    fun open(mark: SilenceMark) {
        if (mark.sameAs(silence)) return
        holding = Holding()
        silence = mark
        grown = START
    }

    /** Puts back what was there before a finger that only wanted to scroll. */
    fun restore(before: Pair<SilenceMark?, Holding>) {
        silence = before.first
        holding = before.second
        grown = SilenceMark.DONE
    }

    /** Lets the bracket grow. [bite] is felt at each end, but not under a finger that may still turn out to scroll. */
    suspend fun grow(
        still: Boolean,
        bite: () -> Unit,
    ) {
        val mark = silence ?: return
        val start = withFrameNanos { it }
        var felt = NO_BITE
        while (grown < SilenceMark.DONE) {
            withFrameNanos { grown = if (still) SilenceMark.DONE else (it - start) / MILLI }
            val bites = if (pressed && grown < SilenceMark.SETTLES) NO_BITE else mark.bites(grown)
            if (bites > felt) bite()
            felt = bites
        }
    }

    fun held(): Pair<SilenceMark?, Holding> = silence to holding

    private companion object {
        const val START = 0.0
        const val NO_BITE = 0
        const val MILLI = 1_000_000.0
    }
}
