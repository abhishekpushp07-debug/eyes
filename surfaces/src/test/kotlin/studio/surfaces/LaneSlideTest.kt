package studio.surfaces

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target
import studio.surfaces.WallSample.MINUTE
import studio.surfaces.WallSample.SECOND
import studio.surfaces.wall.WallState
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The clock of the gate is four minutes ahead. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Minutes of an invented wall and the way of a finger over it.
internal class LaneSlideTest {
    private val state = WallState(WallSample.wrong())
    private val gate = state.wall.feeds.last()
    private val shift get() = state.clock.shift(gate)

    @Test
    fun aFingerHoldsTheLaneAndSlidesIt() =
        hands {
            var ticks = 0
            show(state, tick = { ticks++ })
            hold(on("Gate"), dp = -49)
            assertEquals(4 * MINUTE, shift)
            assertEquals(5, ticks, "one when it lifts, one at each minute")
            assertEquals(gate, state.slide.lifted)
            assertEquals("yard", state.front.id, "to hold a lane is not to touch it")
            assertEquals(0, state.place, "the line has not moved")
            assertTrue("4 min 00 s back" in lane("Gate").label)
        }

    @Test
    fun aHeldLaneStaysUpWhenTheFingerGoes() =
        hands {
            show(state)
            hold(on("Gate"), dp = 0)
            assertEquals(gate, state.slide.lifted)
            assertEquals(0, shift)
        }

    @Test
    fun theButtonsGoSecondBySecond() =
        hands {
            show(state)
            tap(on("Gate"))
            assertNull(state.slide.lifted)
            tap(on("Gate"))
            assertEquals(gate, state.slide.lifted)
            pass(WallHands.SETTLED)
            repeat(241) { tap(BACK) }
            assertTrue("4 min 01 s back" in lane("Gate").label)
            tap(ON)
            assertEquals(4 * MINUTE, shift)
            assertNull(state.marked, "the buttons lie over the hole and are not it")
            tap("As it is")
            assertEquals(0, shift)
            tap(ON)
            assertTrue("0 min 01 s forward" in lane("Gate").label)
            tap(on("Gate"))
            assertNull(state.slide.lifted)
        }

    @Test
    fun aScreenReaderSetsTheSameClock() =
        hands {
            show(state)
            repeat(4) { act("1 min 00 s back") }
            assertEquals(4 * MINUTE, shift)
            assertEquals("4 min 00 s back", lane("Gate").config[SemanticsProperties.StateDescription])
            act("1 min 00 s forward")
            act(BACK)
            assertEquals(3 * MINUTE + SECOND, shift)
            act("As it is")
            assertEquals(0, shift)
        }

    @Test
    fun everySecondCanBeReachedAndAMinuteHolds() {
        state.slide.lift(gate)
        val reached = mutableListOf<Long>()
        repeat(1_500) {
            state.slide.drag(-100.0, 15.0 * SECOND)
            reached += shift
        }
        assertEquals(reached.sorted(), reached, "it never runs back")
        assertTrue(reached.all { it % SECOND == 0L })
        assertEquals((0..150L).toList() - reached.map { it / SECOND }.toSet(), emptyList())
        assertTrue(reached.count { it == MINUTE } in 145..160, "${reached.count { it == MINUTE }}")
    }

    @Test
    fun besideItAFingerMovesTheLineAndOtherLanesOnlyComeForward() =
        hands {
            show(state)
            hold(on("Gate"), dp = -49)
            tap("Stairs")
            assertEquals("stairs", state.front.id)
            assertEquals(gate, state.slide.lifted)
            sweep(on("Corridor"), dp = 10)
            assertTrue(state.place > 0)
            assertEquals(4 * MINUTE, shift)
            sweep(on("Gate"), dp = 12)
            assertEquals(3 * MINUTE, shift)
        }

    @Test
    fun slidingComposesTheNumberAndNoLane() =
        hands {
            show(state)
            state.slide.lift(gate, byHolding = true)
            paint()
            val names =
                composed {
                    repeat(100) {
                        state.slide.drag(-1_000.0, 0.0)
                        paint()
                    }
                }
            assertTrue(names.any { "SetBy" in it }, "$names")
            assertFalse(names.any { "CameraLane" in it || "WallPage" in it }, "$names")
        }

    @Test
    fun setRightItShowsTheHoleThatCanBeKeptAndGiven() =
        hands {
            val kept = mutableListOf<Target>()
            val given = mutableListOf<Target>()
            show(state, give = given::add, keep = kept::add)
            assertFalse(nodes().any { HOLE in it.said })
            hold(on("Gate"), dp = -49)
            assertNull(state.marked, "nothing marks it but a finger")
            tap(HOLE)
            tap("Keep these 3 minutes")
            tap("Kept")
            tap("This is my answer")
            assertEquals(emptyList(), given)
            tap("Confirm")
            val start = state.wall.span.starts
            val hole: Target = SpanTarget(start + 15, start + 18, "north")
            assertEquals(listOf(hole), kept)
            assertEquals(listOf(hole), given)
            state.set(gate, 0)
            assertNull(state.marked, "with the clock as it was there is no hole")
        }

    /** On the line of a lane, above the buttons it has while it is lifted. */
    private fun WallHands.on(name: String) = lane(name).boundsInRoot.topLeft + Offset(150f, 36f)

    @Test
    fun aFingerGoesOnFromWhereTheButtonsLeftIt() {
        state.slide.lift(gate)
        state.slide.step(gate, 61 * SECOND)
        state.slide.drag(0.0, 0.0)
        assertEquals(61 * SECOND, shift)
        state.slide.step(gate, 100 * MINUTE)
        assertEquals(20 * MINUTE - SECOND, shift, "no camera is set further than the wall is long")
    }

    @Test
    fun aTouchMarksTheHoleOnAnyLaneAndAHeldLaneStillLifts() =
        hands {
            state.set(gate, 4 * MINUTE)
            show(state)
            val band = lane("Stairs").boundsInRoot.topLeft + Offset(299f, 36f)
            tap(band)
            assertEquals(state.lanes.holes.single(), state.marked)
            assertEquals("yard", state.front.id)
            tap(band)
            assertNull(state.marked)
            hold(band, dp = 0)
            assertNull(state.marked, "held it is no touch")
            state.slide.drop()
            hold(band, dp = -12)
            assertNull(state.marked)
            assertEquals("stairs", state.slide.lifted?.id)
            assertEquals("yard", state.front.id)
        }

    @Test
    fun whileAWayOutIsOpenALaneIsOnlyChosen() =
        hands {
            state.set(gate, 4 * MINUTE)
            show(state)
            tap(on("Stairs"))
            tap(on("Stairs"))
            assertEquals("stairs", state.slide.lifted?.id)
            pass(WallHands.SETTLED)
            tap("Way out: Upstairs")
            assertNull(state.slide.lifted)
            pass(WallHands.SETTLED)
            hold(on("Yard"), dp = -12)
            assertNull(state.slide.lifted)
            assertEquals("stairs", state.front.id)
            tap(lane("Corridor").boundsInRoot.topLeft + Offset(299f, 36f))
            assertNull(state.marked)
            assertEquals("corridor", state.front.id)
        }

    @Test
    fun theMovementAsPictures() =
        hands {
            state.go(862 * SECOND)
            show(state, WallSample.stills, give = {}, keep = {})
            val pictures = mutableListOf(paint())
            hold(on("Gate"), dp = -49) {
                pass(WallHands.SETTLED)
                pictures += paint()
            }
            pictures += paint()
            tap(HOLE)
            pass(WallHands.SETTLED)
            pictures += paint()
            sideBySide("slide", pictures)
        }

    private fun WallHands.act(name: String) {
        val all = lane("Gate").config[SemanticsActions.CustomActions]
        assertTrue(all.single { it.label == name }.action())
        pass(WallHands.FRAME)
    }

    private companion object {
        const val BACK = "0 min 01 s back"
        const val ON = "0 min 01 s forward"
        const val HOLE = "22:15 to 22:18: no camera has a picture"
    }
}
