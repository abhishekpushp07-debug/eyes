package studio.surfaces.timeline

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.ui.testkit.audit.readAloud
import kotlin.math.sign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The register is seven minutes fast. Touched for real, on a phone of 360 by 640 dp. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class ClockChipTest {
    private val view = NightView(NightSamples.clock)
    private val dial = view.night.dials.single()

    /** In big type the name of the clock needs two lines with air around them, also while the minutes stand there. */
    @Test
    fun theThreadsStandStillWhenHeOnlyTakesTheClock() {
        RuntimeEnvironment.setFontScale(BIG)
        TouchedBoard(view).play {
            val clock = place("Gate register, 7 minutes fast")
            assertTrue(clock.height > TWO * HANDLE)
            assertTrue(clock.top >= AIR && place("otto").top - clock.bottom >= AIR)
            val before = axis.reach.height
            slide(-SHORT, hold())
            assertNotNull(view.turns.turning)
            pass(SETTLES)
            assertEquals(before, axis.reach.height)
        }
    }

    @Test
    fun halfWayTheMarksStandHalfWayAndTheMinutesBesideTheFingerSayHowMany() =
        TouchedBoard(view).play {
            val down = hold()
            val now = strands()
            val (printed, told) = listOf("21:02", "20:55").map { minuteOf(it).minutes }
            for ((part, minutes) in listOf(QUARTER to TWO, HALF to FOUR)) {
                slide(-TRAVEL * part.toFloat(), down)
                assertEquals(part, view.turns.part, CLOSE)
                assertEquals(minutes, view.turns.minutes(dial))
                assertEquals(-ALL_SEVEN * SIX_DEGREES * part, view.turns.lean(dial), CLOSE)
                val lane = view.hung(now, now.lanes.first(), START)
                val knot = lane.strand.knots.single { knot -> knot.things.any { it.note.dial == dial.id } }
                val minute = printed + (told - printed) * part
                assertEquals(now.height(minute), knot.from, CLOSE)
                assertEquals(listOf(now.height(printed)), lane.strand.ghosts.map { it.y })
                assertEquals(Math.rint(minute), lane.captions.first { it.thing.note.dial == dial.id }.minute)
            }
        }

    @Test
    fun aHandThatCatchesItOnItsWayFindsItWhereItIs() =
        TouchedBoard(view).play {
            val down = hold()
            at(MotionEvent.ACTION_UP, slide(-LONG, down), HANDLE, down)
            slide(-A_LITTLE, hold())
            val caught = view.turns.part
            assertTrue(caught > LONG / TRAVEL && caught < FULL)
            pass(SETTLES)
            assertEquals(caught, view.turns.part)
        }

    @Test
    fun letGoInBetweenItRestsAtTheNearerOfItsTwoTimes() =
        TouchedBoard(view).play {
            val ways = listOf(-SHORT to false, -LONG to true, SHORT to true, LONG to false, -FAR to true)
            for ((way, right) in ways) {
                val down = hold()
                at(MotionEvent.ACTION_UP, slide(way, down), HANDLE, down)
                pass(SETTLES)
                assertNull(view.turns.turning)
                assertEquals(right, view.turns.isRight(dial.id))
                assertEquals(if (right) FULL else STANDS, view.turns.hand(dial.id))
            }
        }

    @Test
    fun howeverFarHePullsItGoesPastNeitherOfItsTimes() =
        TouchedBoard(view).play {
            val down = hold()
            for ((way, end) in listOf(-FAR to FULL, FAR to STANDS)) {
                slide(way, down)
                assertEquals(end, view.turns.part)
            }
        }

    @Test
    fun plusMinusAndADoubleTapReachTheSameTwoTimes() =
        TouchedBoard(view).play {
            for ((x, right) in listOf(PLUS to false, MINUS to true, MINUS to true, PLUS to false)) {
                press(x, HANDLE)
                pass(SETTLES)
                assertEquals(right, view.turns.isRight(dial.id))
                assertTrue(view.peek.shown.isEmpty)
            }
            press(MIDDLE, HANDLE)
            press(MIDDLE, HANDLE)
            pass(SETTLES)
            assertTrue(view.turns.isRight(dial.id))
        }

    @Test
    fun oneTouchShowsWhereItSaysSoAndTheNextPutsItAway() =
        TouchedBoard(view).play {
            press(MIDDLE, HANDLE)
            pass(SETTLES)
            assertEquals(dial, view.peek.shown.dial)
            assertTrue(!view.turns.isRight(dial.id))
            press(MIDDLE, HANDLE)
            pass(SETTLES)
            assertTrue(view.peek.shown.isEmpty)
            assertTrue(!view.turns.isRight(dial.id))
        }

    /** Who does not see the rows hears the name of the clock on each of its buttons. */
    @Test
    fun ofTwoClocksEachButtonSaysWhichOneItTurns() {
        val two = NightView(night("row 21:02 %gate", "walk 21:40 %book", dials = listOf("gate -7", "book 10")))
        Glass(still = true).show({ clockChips(two) }) {
            val (gate, book) = listOf("Gate gate", "Gate book").map { listOf("$it, Set it right", "$it, Put it back") }
            val heard = screen.readAloud()
            assertEquals((gate + book).toSet(), heard.filter { "it" in it.split(' ') }.toSet())
            assertEquals(heard.distinct(), heard)
            press(book.first())
            assertEquals(setOf("book"), two.plan.turned)
        }
    }

    @Test
    fun withLessMotionTheMarksMoveOnlyUnderHisFinger() {
        for (still in listOf(true, false)) {
            val other = NightView(NightSamples.clock)
            TouchedBoard(other, still).play {
                press(MINUS, HANDLE)
                assertTrue(other.turns.isRight(dial.id))
                assertEquals(still, other.turns.turning == null)
            }
        }
    }

    /** The silence opens as he turns, and the number in the bracket runs with it. */
    @Test
    fun aBracketGoesAlongAndItsMinutesRun() =
        TouchedBoard(view).play {
            val lane = view.plan.lanes.first()
            val quiet = lane.silences.single { it.after.note.dial == dial.id }
            view.marks.open(SilenceMark(lane.lane.id, quiet, quiet.after.to + A_MINUTE))
            val down = hold()
            for ((part, minutes) in listOf(QUARTER to EIGHT + TWO, HALF to EIGHT + FOUR)) {
                slide(-TRAVEL * part.toFloat(), down)
                assertEquals(minutes, view.turns.now(checkNotNull(view.marks.silence)).minutes)
            }
            at(MotionEvent.ACTION_UP, slide(-TRAVEL, down), HANDLE, down)
            pass(SETTLES)
            assertEquals(
                EIGHT + ALL_SEVEN,
                view.marks.silence
                    ?.gap
                    ?.minutes,
            )
            assertEquals(EIGHT + ALL_SEVEN, view.marks.silence?.minutes)
        }

    @Test
    fun aToolThatClosesUnderHisFingerLeavesNoClockInBetween() =
        TouchedBoard(view).play {
            slide(-LONG, hold())
            assertNotNull(view.turns.turning)
            open = false
            pass(SETTLES)
            assertNull(view.turns.turning)
            assertTrue(view.turns.isRight(dial.id))
        }

    /** Pulled less than half of the way, it goes back to the time that is printed, also when it closes while he pulls. */
    @Test
    fun aToolThatClosesAfterASmallPullLeavesTheClockAsItIsPrinted() {
        for (whilePulled in listOf(false, true)) {
            val other = NightView(NightSamples.clock)
            TouchedBoard(other).play {
                val down = hold()
                slide(-SHORT, down)
                assertNotNull(other.turns.finger)
                assertTrue(other.turns.part > STANDS && other.turns.part < HALF)
                open = false
                if (whilePulled) slide(-SHORT - A_LITTLE, down)
                pass(SETTLES)
                assertNull(other.turns.turning)
                assertNull(other.turns.finger)
                assertTrue(!other.turns.isRight(dial.id))
            }
        }
    }

    /** A clock knows two times, so the step to where it stands already is not offered. */
    @Test
    fun onlyOneOfPlusAndMinusLeadsSomewhere() =
        Glass(still = true).show({ clockChips(view) }) {
            val steps = listOf("Gate register, Set it right", "Gate register, Put it back")
            for (leads in steps + steps.first()) {
                val buttons = nodes(merged = true).filter { node -> steps.any(node::isCalled) }
                assertEquals(TWO, buttons.size)
                val offered = buttons.filterNot { SemanticsProperties.Disabled in it.config }
                assertEquals(listOf(leads), offered.flatMap { it.names })
                press(leads)
            }
        }

    private fun strands() = Strands(view.plan, A_LOOK, WordRoom(FINGER, FINGER))

    private fun TouchedBoard.hold(): Long {
        val down = SystemClock.uptimeMillis()
        at(MotionEvent.ACTION_DOWN, MIDDLE, HANDLE, down)
        return down
    }

    /** Pulls the clock [way] dp from where it was taken. The first dp only tell that this is no tap. */
    private fun TouchedBoard.slide(
        way: Float,
        down: Long,
    ): Float {
        val x = MIDDLE + way + slop * sign(way)
        at(MotionEvent.ACTION_MOVE, x, HANDLE, down)
        return x
    }

    private companion object {
        const val STANDS = 0.0
        const val START = 0.0
        const val A_MINUTE = 1.0
        const val A_LOOK = 2.0
        const val HALF = 0.5
        const val QUARTER = 0.25
        const val A_LITTLE = 1f
        const val CLOSE = 0.01
        const val TRAVEL = 120f
        const val TWO = 2
        const val FOUR = 4
        const val EIGHT = 8
        const val ALL_SEVEN = 7
        const val SIX_DEGREES = 6
        const val BIG = 1.5f
        const val AIR = 12f
        const val SHORT = 50f
        const val LONG = 70f
        const val FAR = 170f
        const val MIDDLE = 200f
        const val MINUS = 24f
        const val PLUS = 336f
        const val HANDLE = 24f
        const val SETTLES = 400L
    }
}
