package studio.surfaces

import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.WallClock
import studio.surfaces.WallSample.MINUTE
import studio.surfaces.WallSample.SECOND
import studio.surfaces.wall.LaneScale
import studio.surfaces.wall.WallState
import studio.surfaces.wall.setBy
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the hand feels and reads while it sets a clock. The clock of the gate is four minutes ahead. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Minutes of an invented wall and the way of a finger over it.
internal class LaneClockTest {
    private val state = WallState(WallSample.wrong())
    private val gate = state.wall.feeds.last()
    private val stairs = state.wall.feeds[1]
    private val shift get() = state.clock.shift(gate)

    /** Or the hand would tell what only the eye should find. */
    @Test
    fun theRightMinuteFeelsLikeEveryOther() {
        for (way in listOf(1, -1)) {
            state.slide.lift(gate)
            state.slide.asItIs(gate)
            var ticks = 0
            val felt =
                List(6 * 600) {
                    if (state.slide.drag(-100.0 * way, 15.0 * SECOND)) ticks++
                    shift * way
                }
            val around = (1..5).map { felt.subList(it * 600 - 300, it * 600 + 300).map { at -> at - it * MINUTE } }
            assertEquals(1, around.toSet().size, "to $way")
            assertTrue(around.first().count { it == 0L } in 145..160)
            assertEquals(6, ticks)
        }
    }

    @Test
    fun aLaneIsLiftedWhereItLies() {
        state.set(gate, 4 * MINUTE)
        state.slide.lift(stairs)
        state.slide.drag(-90.0 * SECOND, 0.0)
        state.slide.lift(gate)
        state.slide.drag(0.0, 0.0)
        assertEquals(4 * MINUTE, shift)
        assertEquals(90 * SECOND, state.clock.shift(stairs))
    }

    @Test
    fun whoeverSetsAClockStopsTheTime() {
        val deeds = listOf<WallState.() -> Unit>({ slide.lift(gate) }, { slide.step(gate, 1) }, { slide.asItIs(gate) })
        for (deed in deeds) {
            state.toggle()
            assertTrue(state.playing)
            state.deed()
            assertFalse(state.playing)
        }
    }

    @Test
    fun atTheEndOfTheWallALaneTurnsWithTheFinger() {
        val end = 20 * MINUTE - SECOND
        state.slide.lift(gate)
        for (way in listOf(1, -1)) {
            state.slide.drag(-1e9 * way, 0.0)
            assertEquals(end * way, shift)
            state.slide.drag(2.0 * SECOND * way, 0.0)
            assertEquals((end - 2 * SECOND) * way, shift)
        }
    }

    @Test
    fun asItIsIsWhatTheStoryHasSaid() {
        val wall = WallSample.wrong().wall
        val told = wall.feeds.map { if (it.id == "gate") it.copy(camera = it.camera.copy(known = true)) else it }
        val known = WallState(WallClock(wall.copy(feeds = told), WallSample.films))
        val lane = known.wall.feeds.last()
        known.slide.step(lane, 30 * SECOND)
        assertEquals(4 * MINUTE + 30 * SECOND, known.clock.shift(lane))
        known.slide.asItIs(lane)
        assertEquals(4 * MINUTE, known.clock.shift(lane))
    }

    /** Between two questions about one wall the story tells whose clock is wrong. */
    @Test
    fun aClockToldOfSinceIsRightAndHisOwnStayAsHeLeftThem() {
        val told = state.wall.feeds.fold(state.clock) { clock, feed -> clock.shifted(feed, 4 * MINUTE) }
        val (first, second) = state.wall.feeds
        state.slide.step(first, 30 * SECOND)
        val next = WallState(told, state)
        assertEquals(listOf(30 * SECOND, 4 * MINUTE), listOf(first, second).map(next.clock::shift))
    }

    /** Ten hours on a small phone: a finger is wider than half a minute there, and seconds still have room. */
    @Test
    fun onALongWallThereIsRoomBetweenTwoMinutes() {
        assertEquals(15.0 * SECOND, LaneScale(1.0, 900.0 * SECOND).minuteReach)
        assertEquals(5.0 * SECOND, LaneScale(1.0, 5.0 * SECOND).minuteReach)
    }

    @Test
    fun aHandThatThePhoneTakesAwayLeavesTheButtons() =
        hands {
            show(state)
            val from = lane("Gate").boundsInRoot.topLeft + Offset(150f, 36f)
            touch(MotionEvent.ACTION_DOWN, from)
            pass(ViewConfiguration.getLongPressTimeout() + 2 * WallHands.FRAME)
            touch(MotionEvent.ACTION_MOVE, from - Offset(12f, 0f))
            assertTrue(nodes().none { it.said == BACK }, "they would move the lane away under the finger")
            touch(MotionEvent.ACTION_CANCEL, from - Offset(12f, 0f))
            pass(WallHands.SETTLED)
            assertFalse(state.slide.held)
            find(BACK)
            assertEquals(MINUTE, shift)
        }

    @Test
    fun theButtonsOfTheLowestLaneComeIntoSight() =
        hands {
            val wall = WallState(WallSample.clock(6))
            show(wall)
            wall.slide.lift(wall.wall.feeds.last())
            pass(WallHands.SETTLED)
            val button = find(BACK).boundsInRoot
            assertTrue(button.height >= 40f && button.bottom <= WallHands.HIGH, "$button")
        }

    @Test
    fun onlyALaneThatWasSetSaysSo() =
        hands {
            show(state)
            state.set(stairs, 11 * MINUTE + 5 * SECOND)
            val said =
                listOf(
                    "Yard",
                    "Stairs",
                    "Gate",
                ).map { lane(it).config.getOrNull(SemanticsProperties.StateDescription) }
            assertEquals(listOf(null, "11 min 05 s back", null), said)
            state.slide.asItIs(stairs)
            assertNull(lane("Stairs").config.getOrNull(SemanticsProperties.StateDescription))
        }

    @Test
    fun theNumberIsMinutesAndSeconds() {
        val words = Words.of("en")
        val said = listOf(0L, 9, -9, 60, 659, -3_599).map(words::setBy)
        val wanted =
            listOf(
                "0 min 09 s back",
                "0 min 09 s forward",
                "1 min 00 s back",
                "10 min 59 s back",
                "59 min 59 s forward",
            )
        assertEquals(listOf("As it is") + wanted, said)
    }

    private companion object {
        const val BACK = "0 min 01 s back"
    }
}
