package studio.surfaces.timeline

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Two clocks under quick fingers, and a clock that turns while another finger lies on the night. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class TwoHandsTest {
    private val view = NightView(NightSamples.clock)
    private val pair =
        NightView(night("row 21:07 %book", "car 21:30 %gate", "late 23:00", dials = listOf("book -7", "gate 5")))

    @Test
    fun aSecondTouchCountsOnlyOnTheSameClock() =
        TouchedBoard(pair).play {
            press(MIDDLE, UPPER)
            press(MIDDLE, LOWER)
            assertTrue(pair.plan.turned.isEmpty())
            assertEquals(
                "gate",
                pair.marks.holding.dial
                    ?.id,
            )
            press(MIDDLE, LOWER)
            assertEquals(setOf("gate"), pair.plan.turned)
            press(MIDDLE, LOWER)
            assertEquals(setOf("gate"), pair.plan.turned)
        }

    @Test
    fun theFingerThatHeldTheOtherClockLeavesThisOneAlone() =
        TouchedBoard(pair).play {
            val down = SystemClock.uptimeMillis()
            val spots = mutableMapOf(ONE to Offset(MIDDLE, UPPER))

            fun does(
                type: Int,
                finger: Int,
                spot: Offset,
            ) {
                spots[finger] = spot
                fingers(type, down, finger, spots)
            }
            does(MotionEvent.ACTION_DOWN, ONE, Offset(MIDDLE, UPPER))
            does(MotionEvent.ACTION_MOVE, ONE, Offset(MIDDLE - PULLED, UPPER))
            assertEquals("book", pair.turns.turning?.dial)
            does(MotionEvent.ACTION_POINTER_DOWN, TWO, Offset(MIDDLE, LOWER))
            does(MotionEvent.ACTION_MOVE, TWO, Offset(MIDDLE + PULLED, LOWER))
            val part = pair.turns.part
            assertTrue(part > START && pair.turns.turning?.dial == "gate")
            does(MotionEvent.ACTION_MOVE, ONE, Offset(MIDDLE + PULLED, UPPER))
            assertEquals(part, pair.turns.part)
            does(MotionEvent.ACTION_POINTER_UP, ONE, Offset(MIDDLE + PULLED, UPPER))
            assertNotNull(pair.turns.finger)
            assertEquals(part, pair.turns.part)
        }

    /** The bracket had 8 minutes when the finger came. The clock made them 15 while it lay there. */
    @Test
    fun theBracketSaysOnlyWhatTheNightHas() {
        for (minute in listOf("23:30", "21:06", "21:24")) {
            val own = NightView(NightSamples.clock)
            TouchedBoard(own).play {
                own.marks.open(own.mark())
                val rests = Offset(THREAD, names.toFloat() + axis.y(minuteOf(minute).minutes).toFloat())
                val down = SystemClock.uptimeMillis()
                fingers(MotionEvent.ACTION_DOWN, down, ONE, mapOf(ONE to rests))
                val both = mapOf(ONE to rests, TWO to Offset(MINUS, UPPER))
                fingers(MotionEvent.ACTION_POINTER_DOWN, down, TWO, both)
                fingers(MotionEvent.ACTION_POINTER_UP, down, TWO, both)
                pass(SETTLES)
                assertTrue(own.plan.turned.isNotEmpty())
                for (way in listOf(A_LITTLE, PULLED, PULLED + PULLED)) {
                    fingers(MotionEvent.ACTION_MOVE, down, ONE, mapOf(ONE to rests + Offset(START.toFloat(), way)))
                    own.isTrue()
                    // Only a finger that draws opens another one.
                    if (way == A_LITTLE) assertTrue(own.marks.grown >= SilenceMark.DONE, "it grew again")
                }
                fingers(MotionEvent.ACTION_CANCEL, down, ONE, mapOf(ONE to rests))
                own.isTrue()
                assertEquals(TURNED, own.marks.silence?.minutes)
            }
        }
    }

    /** While he holds the clock a bracket that cannot go with it stays closed, whatever the other finger does. */
    @Test
    fun noFingerOpensABracketThatCannotGoWithTheClock() {
        val small = NightView(night("tea 20:50", "row 21:00 %book", "late 23:00", dials = listOf("book -7")))
        TouchedBoard(small).play {
            val quiet =
                small.plan.lanes
                    .single()
                    .silences
                    .first()
            small.marks.open(
                SilenceMark(
                    small.night.lanes
                        .single()
                        .id,
                    quiet,
                    quiet.after.to + ONE,
                ),
            )
            val rests = Offset(EMPTY, names.toFloat() + axis.y(minuteOf("22:00").minutes).toFloat())
            val down = SystemClock.uptimeMillis()
            fingers(MotionEvent.ACTION_DOWN, down, ONE, mapOf(ONE to rests))
            val other = Offset(MIDDLE, UPPER)
            fingers(MotionEvent.ACTION_POINTER_DOWN, down, TWO, mapOf(ONE to rests, TWO to other))
            val pulled = other - Offset(PULLED, START.toFloat())
            fingers(MotionEvent.ACTION_MOVE, down, TWO, mapOf(ONE to rests, TWO to pulled))
            assertNotNull(small.turns.turning)
            assertNull(small.marks.silence)
            val moved = rests + Offset(START.toFloat(), A_LITTLE)
            fingers(MotionEvent.ACTION_MOVE, down, ONE, mapOf(ONE to moved, TWO to pulled))
            assertNull(small.marks.silence)
        }
    }

    /** The words on the glass stay, so no thread moves. Who does not see the hand of the clock hears where it stands. */
    @Test
    fun aReaderHearsThatTheClockStandsRight() =
        TouchedBoard(view).play {
            assertEquals(listOf(FAST), spoken())
            press(MINUS, UPPER)
            assertEquals(listOf("$FAST, now set right"), spoken())
            assertTrue(place(FAST).height > START)
            press(PLUS, UPPER)
            assertEquals(listOf(FAST), spoken())
        }

    @Test
    fun aClockHeHasLetGoArrivesAlsoWhenTheToolCloses() =
        TouchedBoard(view).play {
            press(MINUS, UPPER)
            assertNotNull(view.turns.turning)
            open = false
            pass(SETTLES)
            assertNull(view.turns.turning)
            assertTrue(view.plan.turned.isNotEmpty())
        }

    private fun NightView.mark(): SilenceMark {
        val lane = plan.lanes.first()
        val quiet = lane.silences.single { it.after.note.dial != null }
        return SilenceMark(lane.lane.id, quiet, quiet.after.to + ONE)
    }

    private fun NightView.isTrue() {
        val mark = marks.silence ?: return
        assertTrue(plan.lanes.flatMap { it.silences }.any { it === mark.quiet }, "${mark.minutes} minutes")
        assertEquals(mark.gap.minutes, mark.minutes)
    }

    private companion object {
        const val ONE = 1
        const val TWO = 2
        const val START = 0.0
        const val TURNED = 15
        const val UPPER = 24f
        const val LOWER = 72f
        const val MIDDLE = 200f
        const val MINUS = 24f
        const val PLUS = 336f
        const val FAST = "Gate register, 7 minutes fast"
        const val THREAD = 63f
        const val EMPTY = 300f
        const val A_LITTLE = 3f
        const val PULLED = 50f
        const val SETTLES = 400L
    }
}
