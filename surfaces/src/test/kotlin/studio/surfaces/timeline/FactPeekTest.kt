package studio.surfaces.timeline

import android.os.SystemClock
import android.view.MotionEvent
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Touched for real, on a phone of 360 by 640 dp. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class FactPeekTest {
    private val view = NightView(NightSamples.papers)

    @Test
    fun aSplitHoldsItsTwoFactsAndTheyLieAsTheyHang() =
        TouchedBoard(view).play {
            tap(at("21:09"))
            val slips = view.abreast(view.peek.shown.things).map(view.night::slip)
            assertEquals(listOf("Kit", "Gate register"), slips.map(Slip::paper))
            assertEquals(listOf("reading room", "east gate"), slips.map(Slip::place))
            assertEquals("Cart in, one crate, two people, 21:09, east gate, Gate register", slips.last().said)
            assertEquals(RISEN, view.peek.risen)
            assertTrue(view.plan.parts(view.abreast(view.peek.shown.things)))
        }

    @Test
    fun aSlipSaysTheTrueTimeOnlyWhereATurnedClockMovedIt() {
        fun times(turned: Set<String>) =
            NightPlan(view.night, turned)
                .lanes
                .single()
                .things
                .associate { it.note.paper to view.night.slip(it).time }
        assertEquals(listOf("21:09"), times(emptySet())["Gate register"])
        assertEquals(listOf("21:09 on paper", "Really 21:02"), times(setOf("register"))["Gate register"])
        assertEquals(times(emptySet()) - "Gate register", times(setOf("register")) - "Gate register")
    }

    @Test
    fun aRingGoesAroundAllTheInkOfAThingAndAMinuteInsideAStayHasItsOwn() {
        val strands = Strands(NightPlan(NightSamples.split), A_LOOK, WordRoom(FINGER, FINGER))
        val strand = strands.lanes.single()
        val (stay, minute) = listOf("desk", "bill").map { name -> strand.lane.things.first { it.note.words == name } }
        val rings = listOf(stay, minute).map { checkNotNull(strands.inkOf(strand, it)) }
        assertEquals(listOf(true, false), rings.map(HeldInk::parted))
        assertEquals(listOf(Side.MIDDLE.lean, Side.SECOND.lean), rings.map(HeldInk::lean))
        assertEquals(strands.height(stay.to), rings.first().to)
        assertTrue(rings.last().from < strands.height(minute.from))
        assertNull(Strands(NightPlan(NightSamples.papers), A_LOOK, WordRoom(FINGER, FINGER)).inkOf(strand, others()))
    }

    private fun others() =
        view.plan.lanes
            .single()
            .things
            .first()

    @Test
    fun aThirdTouchLetsTheOlderOneGoAndTheSameOneTwiceLetsItGoToo() =
        TouchedBoard(view).play {
            tap(at("20:00"))
            assertEquals(listOf("20:00"), held())
            pullUp()
            tap(at("24:05"))
            assertEquals(listOf("20:00", "00:05"), held())
            takeFromKnot()
            assertEquals(listOf("00:05", "21:41"), held())
            assertTrue(!view.plan.parts(view.peek.shown.things))
            tap(at("24:05"))
            assertEquals(listOf("21:41"), held())
        }

    @Test
    fun aFingerOnTheThreadLeavesTheSlipAloneUntilItIsLifted() =
        TouchedBoard(view).play {
            tap(at("20:00"))
            tap(axis.reach.height.toFloat() - view.peek.height.toFloat() / SIDES)
            assertEquals(listOf("20:00"), held())
            val down = SystemClock.uptimeMillis()
            touch(MotionEvent.ACTION_DOWN, at("23:00"), down)
            pass(LONG)
            assertNotNull(view.marks.silence)
            assertEquals(listOf("20:00") to RISEN, held() to view.peek.risen)
            touch(MotionEvent.ACTION_UP, at("23:00"), down)
            pass(LONG)
            assertNotNull(view.marks.silence)
            assertTrue(view.peek.shown.isEmpty && view.peek.risen < RISEN)
        }

    @Test
    fun withLessMotionNothingSlides() {
        for (still in listOf(true, false)) {
            val other = NightView(NightSamples.papers)
            TouchedBoard(other, still).play {
                tap(at("20:00"))
                val down = SystemClock.uptimeMillis()
                touch(MotionEvent.ACTION_DOWN, at("20:00"), down)
                touch(MotionEvent.ACTION_UP, at("20:00"), down)
                repeat(SIDES) { frame() }
                assertEquals(still, other.peek.risen == EDGE)
            }
        }
    }

    /** Opens the knot of two and takes the later one. */
    private fun TouchedBoard.takeFromKnot() {
        if (view.peek.shown.several
                .isEmpty()
        ) {
            tap(at("21:41"))
        }
        pressLast(view.peek.shown.several.size)
    }

    /** The slip lies on the end of the night, and that is one pull away though the whole night is on the screen. */
    private fun TouchedBoard.pullUp() {
        val slip = axis.reach.height - view.peek.height
        assertTrue(at("24:05") > slip)
        val down = SystemClock.uptimeMillis()
        for (type in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP)) {
            touch(type, if (type == MotionEvent.ACTION_DOWN) at("23:00") else at("23:00") - PULL, down)
        }
        pass(LONG)
        assertTrue(at("24:05") < slip)
    }

    @Test
    fun aKnotOfTwoIsAPileUntilHeTakesOne() =
        TouchedBoard(view).play {
            tap(at("21:41"))
            assertEquals(
                listOf("21:40", "21:41"),
                view.peek.shown.several
                    .map {
                        it.fact.at.clock
                            .format()
                    },
            )
            assertEquals(emptyList(), held())
            takeFromKnot()
            assertEquals(listOf("21:41"), held())
            assertTrue(
                view.peek.shown.several
                    .isEmpty(),
            )
        }

    /** The one he holds and the one he does not lie in the same pile, and only the first has a ring there. */
    @Test
    fun onlyTheHeldRowOfThePileHasARing() =
        TouchedBoard(view).play {
            tap(at("21:41"))
            val top = (axis.reach.height + names - view.peek.height).toInt()
            val rows = view.peek.height.toInt() / SIDES
            val (first, last) = listOf(top, top + rows).map { it until it + rows }
            assertEquals(NONE to NONE, dots(first) to dots(last))
            takeFromKnot()
            tap(at("21:41"))
            assertEquals(NONE, dots(first))
            assertTrue(dots(last) > NONE)
        }

    @Test
    fun aLongPaperLeavesMoreThanHalfOfTheNightInSightAndScrolls() {
        val long = NightView(night("line_after_line_".repeat(LINES) + " 21:00", "way 23:00"))
        TouchedBoard(long).play {
            tap(axis.y(minuteOf("21:00").minutes).toFloat())
            val whole = axis.reach.height + names
            assertTrue(long.peek.height > whole / FOUR && long.peek.height < whole / SIDES)
            assertTrue(pulled().second > NONE)
            pull(long)
            assertTrue(pulled().first > NONE)
        }
    }

    /** He has read one paper to its end. The next one begins where it begins (decision 151). */
    @Test
    fun anotherPaperBeginsAtItsFirstLine() {
        val long = NightView(night("line_after_line_".repeat(LINES) + " 21:00", "way 21:40", "back 23:00"))
        TouchedBoard(long).play {
            tap(axis.y(minuteOf("21:00").minutes).toFloat())
            pull(long)
            assertTrue(pulled().first > NONE)
            tap(axis.y(minuteOf("21:40").minutes).toFloat())
            assertEquals(SIDES, long.peek.shown.things.size)
            assertEquals(NONE.toFloat(), pulled().first)
        }
    }

    private fun TouchedBoard.pull(long: NightView) {
        val down = SystemClock.uptimeMillis()
        val middle = (axis.reach.height + names - long.peek.height / SIDES).toFloat()
        at(MotionEvent.ACTION_DOWN, PULL, middle, down)
        at(MotionEvent.ACTION_MOVE, PULL, middle - PULL, down)
        at(MotionEvent.ACTION_UP, PULL, middle - PULL, down)
    }

    @Test
    fun aStayInsideALongerOneInAnotherPlaceHasItsRingOnItsOwnStrand() {
        val small = NightPlan(night("tea 21:00-22:00 @hall", "way 21:20-21:40 @gate"))
        val strands = Strands(small, A_LOOK, WordRoom(FINGER, FINGER))
        val strand = strands.lanes.single()
        val (long, short) = strand.lane.things.map { checkNotNull(strands.inkOf(strand, it)) }
        assertEquals(Side.MIDDLE.lean to true, long.lean to long.parted)
        assertEquals(Side.SECOND.lean to false, short.lean to short.parted)
    }

    /** Of the names above it is the thread he used least lately that makes room for another. */
    @Test
    fun aRowOfThePileUsesItsThread() {
        val four = NightView(night("lamp 21:40 /a", "door 21:41 /a", "way 20:00 /b", "tea 20:05 /c", "call 20:30 /d"))
        TouchedBoard(four).play {
            val names = four.shown(fitting = SHOWN)
            tap(axis.y(minuteOf("21:41").minutes).toFloat())
            pressLast(four.peek.shown.several.size)
            assertEquals(
                listOf("door"),
                four.peek.shown.things
                    .map { it.note.words },
            )
            val last =
                four.night.lanes
                    .last()
                    .id
            four.choose(last, SHOWN)
            assertEquals(listOf(names.first(), last, names.last()), four.shown(SHOWN))
        }
    }

    @Test
    fun theNightMakesRoomOnlyForWhatWouldLieUnderTheSlip() =
        TouchedBoard(view).play {
            val before = axis
            tap(at("20:00"))
            assertTrue(view.peek.height > FINGER)
            assertEquals(before.top, axis.top)
            tap(at("20:00"))
            assertTrue(view.peek.shown.isEmpty)

            tap(at("24:05"))
            val under = axis.reach.height - view.peek.height - at("24:05")
            assertTrue(under > FINGER / SIDES && under <= FINGER)
            assertEquals(before.scale, axis.scale)
            view.resize(axis.reach.height - FINGER)
            assertEquals(view.peek.height, axis.reach.foot)
            view.resize(axis.reach.height + FINGER)
            tap(at("24:05"))
            assertEquals(before, axis)
        }

    @Test
    fun whatHeStillHoldsComesBackIntoSight() =
        TouchedBoard(view).play {
            tap(at("20:00"))
            pullUp()
            tap(at("24:05"))
            assertTrue(at("20:00") < EDGE)
            tap(at("24:05"))
            assertEquals(listOf("20:00"), held())
            assertTrue(at("20:00") > FINGER / SIDES)
        }

    private fun TouchedBoard.at(time: String): Float = axis.y(minuteOf(time).minutes).toFloat()

    private fun held(): List<String> =
        view.peek.shown.things
            .map {
                it.fact.at.clock
                    .format()
            }

    private companion object {
        const val RISEN = 1f
        const val LONG = 200L
        const val SHOWN = 3
        const val NONE = 0
        const val FOUR = 4
        const val LINES = 40
        const val SIDES = 2
        const val A_LOOK = 2.0
        const val EDGE = 0f
        const val PULL = 200f
    }
}
