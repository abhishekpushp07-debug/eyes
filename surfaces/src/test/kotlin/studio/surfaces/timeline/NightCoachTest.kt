package studio.surfaces.timeline

import org.junit.Test
import studio.script.model.story.LaneId
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NightCoachTest {
    private var told = NONE
    private val coach = NightCoach(seen = false) { told++ }

    @Test
    fun theTouchIsShownOnceAndNeverAgain() {
        assertNull(coach.open(emptyList(), still = false))
        assertEquals(NONE, told, "A night without a bare stretch has shown nothing yet")
        assertIs<NightHint.Hand>(coach.open(listOf(long, short), still = false))
        assertNull(coach.open(listOf(long, short), still = false))
        assertEquals(ONCE, told)
        assertNull(NightCoach(seen = true) { told++ }.open(listOf(long, short), still = false))
        assertEquals(ONCE, told)
    }

    @Test
    fun theHandGoesToTheShortestStretchAFingerFitsInto() {
        assertEquals(short, assertIs<NightHint.Hand>(coach.open(listOf(long, thin, short), still = false)).bare)
    }

    @Test
    fun whereTheHandWouldPointAtTheOnlySilenceItIsSaidInWords() {
        assertEquals(NightHint.Words, coach.open(listOf(long, thin), still = false))
        assertEquals(NightHint.Words, NightCoach(seen = false) {}.open(listOf(long, short), still = true))
    }

    @Test
    fun theHandLetsGoBeforeEitherEnd() {
        val hand = NightHint.Hand(long)
        val moments = (NONE..NightHint.Hand.GONE.toInt()).map { it.toDouble() }
        assertTrue(moments.all { hand.span(it).start > long.from && hand.span(it).endInclusive < long.to })
        assertEquals(hand.span(NOTHING).start, hand.span(NOTHING).endInclusive)
        assertTrue(
            moments.map { hand.ink(it) }.let { it.first() == NOTHING && it.last() == NOTHING && it.max() < FIRM },
        )
        // The thread gives only under a finger that lies on it.
        assertTrue(moments.filter { hand.span(it).run { endInclusive > start } }.all { hand.press(it) == FIRM })
    }
}

private const val NONE = 0
private const val ONCE = 1
private const val NOTHING = 0.0
private const val FIRM = 1.0
private val long = stretch("0 90 300")
private val short = stretch("100 120 60")
private val thin = stretch("130 140 30")

private fun stretch(minutesAndHeight: String): BareStretch {
    val (from, to, height) = minutesAndHeight.split(' ').map { it.toDouble() }
    return BareStretch(LaneId("jo"), from, to, height)
}
