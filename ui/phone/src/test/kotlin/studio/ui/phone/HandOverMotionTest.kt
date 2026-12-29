package studio.ui.phone

import androidx.compose.ui.graphics.Color
import org.junit.Test
import studio.kernel.StoryInstant
import studio.ui.phone.phone.HandOverFrame
import studio.ui.phone.phone.HandOverMoment
import studio.ui.phone.phone.HandOverPart
import studio.ui.phone.phone.HandOverState
import studio.ui.phone.phone.PhoneLook
import studio.ui.phone.phone.PhoneTurn
import studio.ui.phone.phone.handOverMs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Places on the timeline, minutes and frame counts are samples.
@Suppress("MagicNumber")
internal class HandOverMotionTest {
    private val old = PhoneTurn(0, PhoneLook(Color.Blue), StoryInstant(TEN))
    private val other = PhoneTurn(40, PhoneLook(Color.Red), StoryInstant(TEN - HOUR))
    private val third = PhoneTurn(70, PhoneLook(Color.Green), StoryInstant(TEN + 1))

    @Test
    fun whateverHappensAtAnyOfTheFiveMomentsEndsOnTheOtherPhone() {
        for (moment in HandOverMoment.entries) {
            for (total in listOf(handOverMs(0, false), handOverMs(2, false))) {
                val now = change(total).at(moment)
                // A rotation or a pocket keeps the state, a killed process finds the turn alone, and the story may speak on.
                val later = other.copy(hour = StoryInstant(TEN - HOUR + 1))
                for (after in listOf(now, now.seen(0), HandOverState(now.turn), now.follow(later, total))) {
                    val end = after.at(HandOverMoment.HELD)
                    assertEquals(other.row, end.turn.row, "$moment")
                    assertEquals(end, end.follow(end.turn, total))
                }
                // Back and touches are swallowed as long as it moves and belong to the lock screen afterwards.
                assertEquals(moment != HandOverMoment.HELD, now.moving, "$moment")
                assertFalse(HandOverState(now.turn).moving)
            }
        }
    }

    @Test
    fun aSecondChangeOnTheWayBringsTheLaterPhone() {
        for (moment in HandOverMoment.entries) {
            val now = change(WHOLE).at(moment)
            val next = now.follow(third, WHOLE)
            assertEquals(third, next.at(HandOverMoment.HELD).turn)
            // In the dark nobody has seen the phone that was skipped. Once it is up it has to be laid down like any other.
            val dark = moment <= HandOverMoment.DARK
            assertEquals(if (dark) old else other, next.from, "$moment")
            assertEquals(if (dark) now.elapsedMs else 0, next.elapsedMs, "$moment")
        }
    }

    @Test
    fun itTakesTheSameTimeEveryTimeAndHalfOfItFromTheThirdChangeOn() {
        assertEquals(listOf(WHOLE, WHOLE, WHOLE / 2, WHOLE / 2), listOf(0, 1, 2, 13).map { handOverMs(it, false) })
        for (total in listOf(WHOLE, WHOLE / 2)) {
            var state = change(total)
            var drawn = 0L
            while (state.moving) state = state.seen(FRAME).also { drawn += FRAME }
            assertTrue(drawn - total in 0 until FRAME, "$drawn of $total")
        }
        assertEquals(0, handOverMs(0, reduced = true))
        assertFalse(change(0).moving)
        // A long stall costs one short step, a clock that jumps back none.
        assertEquals(50, change(WHOLE).seen(4_000).elapsedMs)
        assertEquals(0, change(WHOLE).seen(-5).elapsedMs)
    }

    @Test
    fun onlyAClockThatGoesBackRuns() {
        val back = change(WHOLE)
        assertEquals(listOf("10:00", "09:30", "09:00"), listOf(0f, 0.5f, 1f).map { back.hour(it)?.clock?.format() })
        // Twenty minutes after midnight, back to five minutes before it.
        val midnight = StoryInstant(20_000L * 1_440L)
        val evening = HandOverState(old.copy(hour = midnight + 20)).follow(other.copy(hour = midnight + -5), WHOLE)
        val figures = listOf(0f, 0.79f, 0.84f, 1f).map { evening.hour(it) }
        assertEquals(listOf("00:20", "00:00", "23:59", "23:55"), figures.map { it?.clock?.format() })
        assertEquals(listOf(true, true, false, false), figures.map { it?.date == midnight.date })
        val on = HandOverState(old).follow(third, WHOLE)
        assertEquals(third.hour, on.hour(0f))
        assertEquals(null, HandOverState(old).follow(third.copy(hour = null), WHOLE).hour(0f))
    }

    @Test
    fun theHourIsAloneInTheDarkForSixTenthsOfASecond() {
        for (ms in HandOverMoment.LOWER.untilMs until HandOverMoment.DARK.untilMs) {
            val frame = HandOverFrame(ms)
            assertEquals(listOf(1f, 0f), listOf(frame[HandOverPart.FALLEN], frame[HandOverPart.RISEN]), "$ms")
        }
        assertEquals(600, HandOverMoment.DARK.untilMs - HandOverMoment.LOWER.untilMs)
        assertTrue(HandOverPart.entries.all { HandOverFrame(0)[it] == 0f && HandOverFrame(WHOLE)[it] == 1f })
    }

    private fun change(total: Long) = HandOverState(old).follow(other, total)

    private fun HandOverState.at(goal: HandOverMoment): HandOverState =
        generateSequence(this) { it.seen(FRAME) }.first { it.moment >= goal }

    private companion object {
        const val WHOLE = 2_400L
        const val FRAME = 16L
        const val HOUR = 60L
        const val TEN = 20_000L * 1_440L + 10 * HOUR
    }
}
