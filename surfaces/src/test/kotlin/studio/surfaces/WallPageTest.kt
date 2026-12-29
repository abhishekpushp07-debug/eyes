package studio.surfaces

import android.view.MotionEvent
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.story.DarkSpan
import studio.script.model.story.FeedPicture
import studio.surfaces.WallSample.MINUTE
import studio.surfaces.WallSample.SECOND
import studio.surfaces.wall.WallState
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Minutes and frames of an invented wall.
@OptIn(InternalComposeTracingApi::class)
internal class WallPageTest {
    private val state = WallState(WallSample.clock(4))

    @Test
    fun aDragOverTenThousandPlacesComposesNothing() =
        hands {
            val stills = CountingStills(WallSample.stills)
            show(state, stills)
            val from = lane("Stairs").boundsInRoot.center
            touch(MotionEvent.ACTION_DOWN, from)
            touch(MotionEvent.ACTION_MOVE, from + Offset(30f, 0f))
            paint()
            val drawn = stills.asked
            val places = mutableSetOf<Long>()
            val composed =
                composed {
                    repeat(10_000) { move ->
                        touch(MotionEvent.ACTION_MOVE, from + Offset(30f + move % 400 * 0.4f, 0f))
                        places += state.place
                        if (move % 100 == 0) paint()
                    }
                }
            assertTrue(places.size > 300, "${places.size} places")
            assertTrue(stills.asked >= drawn + 400, "the pictures are drawn again: ${stills.asked}")
            assertEquals(emptySet(), composed, "composed while dragging")
            touch(MotionEvent.ACTION_UP, from)
            val changed =
                composed {
                    state.bring(
                        state.clock.wall.feeds
                            .last(),
                    )
                    paint()
                }
            assertTrue(changed.any { "CameraLane" in it }, "a lane that changes is counted: $changed")
        }

    @Test
    fun aTouchBringsACameraToTheFrontAndLeavesTheTime() =
        hands {
            state.go(404 * SECOND)
            show(state)
            assertFalse(lane("Corridor").config[SemanticsProperties.Selected])
            tap("Corridor")
            assertTrue(lane("Corridor").config[SemanticsProperties.Selected])
            assertEquals("corridor", state.front.id)
            assertEquals(404 * SECOND, state.place)
        }

    @Test
    fun theHeadLineSaysTheCamerasAndBothEnds() =
        hands {
            show(state)
            find("4 cameras, 22:00 to 22:20")
        }

    /** The line of a lane is 246 dp long. */
    @Test
    fun aFingerFromEndToEndGoesFromTheFirstToTheLastMinute() =
        hands {
            show(state)
            val start = Offset(102f, lane("Stairs").boundsInRoot.center.y)
            sweep(start, dp = 123)
            assertEquals(10 * MINUTE, state.place)
            state.go(0)
            sweep(start, dp = 246)
            assertEquals(state.clock.places.last, state.place)
        }

    @Test
    fun theHandFeelsACatchOnce() =
        hands {
            var ticks = 0
            state.go(200 * SECOND)
            show(state, tick = { ticks++ })
            sweep(Offset(150f, lane("Stairs").boundsInRoot.center.y), dp = 24)
            assertTrue(state.place > 300 * SECOND, "${state.place}")
            assertEquals(1, ticks)
        }

    /** Every time stands at the right end of its lane. A camera that has been set differs from the others there. */
    @Test
    fun everyLaneSaysTheTimeOfItsOwnCamera() =
        hands {
            val clock = WallSample.clock(4)
            val gate = clock.wall.feeds.last()
            val wall = WallState(clock.shifted(gate, 2 * MINUTE)).apply { go(3 * MINUTE) }
            show(wall)
            val before = times(wall)
            assertEquals(before[1], before[2], "the same time looks the same")
            assertTrue(before[1].toSet().size > 2, "there is a time")
            wall.go(5 * MINUTE)
            assertEquals(before.last(), times(wall)[1], "two minutes ahead")
            assertFalse(before.last() == before[1])
        }

    @Test
    fun whatAFingerDoesStopsTheClock() {
        for (deed in listOf<WallState.() -> Unit>({ drag(1.0, 0.0) }, { step(1) }, { toggle() })) {
            val wall = WallState(WallSample.clock(4)).apply { toggle() }
            assertTrue(wall.playing)
            wall.deed()
            assertFalse(wall.playing)
        }
    }

    @Test
    fun aCallStopsTheClock() =
        hands {
            show(state)
            tap("Play")
            assertTrue(state.playing)
            leaves()
            assertFalse(state.playing)
        }

    @Test
    fun aPageThatLayUnderAnotherGoesOnWhereItWas() {
        state.go(401 * SECOND)
        state.toggle()
        state.tick(60_000)
        assertEquals(401 * SECOND + 100, state.place)
    }

    /** The film of this camera begins in its fifth second, between two frames. */
    @Test
    fun aStepKeepsToTheFramesOfAFilmThatIsCut() {
        val clock = WallSample.clock(4)
        val gate = clock.wall.feeds.last()
        val wall = WallState(clock.shifted(gate, 24_013)).apply { bring(gate) }
        assertEquals(FeedPicture.Film(AssetId("gate-film"), 100), wall.clock.picture(gate, 0))
        wall.step(1)
        assertEquals(27, wall.place)
    }

    /** Cut by its own wrong clock, a camera has no record of the last minutes once it is set right. */
    @Test
    fun aCameraWithoutARecordSaysSo() =
        hands {
            val clock = WallSample.clock(4, fast = mapOf("gate" to 2 * MINUTE))
            val gate = clock.wall.feeds.last()
            val wall = WallState(clock.shifted(gate, 2 * MINUTE)).apply { bring(gate) }
            wall.go(10 * MINUTE)
            assertNull(wall.blind)
            wall.go(19 * MINUTE)
            assertEquals(FeedPicture.Outside, wall.blind)
            show(wall)
            find("Not recorded at this time")
        }

    @Test
    fun theLineIsDrawnToAMovementAndLetsGoWithoutAJump() {
        val event = 250 * SECOND
        state.go(event - 40 * SECOND)
        var caught = 0
        var first = 0
        var held = 0
        var last = state.place
        repeat(800) { move ->
            if (state.drag(100.0, reach = 20.0 * SECOND)) caught++
            if (caught == 0) first = move
            assertTrue(state.place >= last, "it never runs back")
            assertTrue(state.place - last <= 200, "from $last to ${state.place}")
            if (state.place == event) held++
            last = state.place
        }
        assertEquals(1, caught)
        assertTrue(first in 295..300, "caught ten seconds before the beginning: $first")
        assertTrue(held > 100, "$held steps on the beginning")
        assertTrue(abs(state.place - (event + 40 * SECOND)) <= SECOND, "${state.place}")
        assertFalse(state.drag(-1e9, 0.0))
        assertEquals(0, state.place)
    }

    @Test
    fun aSecondIsASecondWhileSomebodyMovesAndQuietIsRacedThrough() {
        state.go(401 * SECOND)
        state.toggle()
        repeat(100) { state.tick(16) }
        assertEquals(401 * SECOND + 1_600, state.place)
        state.go(427 * SECOND)
        var frames = 0
        while (state.place < 660 * SECOND) {
            state.tick(16)
            frames++
        }
        assertEquals(660 * SECOND, state.place)
        assertTrue(frames * 16 < 4_000, "${frames * 16} ms for four minutes")
        assertTrue(state.playing)
        state.go(state.clock.places.last - 5)
        state.tick(16)
        assertFalse(state.playing)
        state.toggle()
        assertEquals(0, state.place)
    }

    @Test
    fun oneStepIsOneFrameForwardAndBack() {
        state.go(401 * SECOND)
        repeat(30) { frame ->
            assertEquals(FeedPicture.Film(AssetId("yard-film"), frame), state.clock.picture(state.front, state.place))
            state.step(1)
        }
        repeat(31) { state.step(-1) }
        assertEquals(FeedPicture.Quiet, state.clock.picture(state.front, state.place))
        state.before()
        assertEquals(250 * SECOND, state.place)
        state.next()
        assertEquals(401 * SECOND, state.place)
    }

    @Test
    fun aCameraIsBlindOnlyWhereItIsDark() {
        val dark = WallState(WallSample.clock(4, listOf(DarkSpan(8 * MINUTE, 9 * MINUTE, "Covered"))))
        assertEquals(emptyList(), dark.clock.wall.faults(WallSample.films))
        dark.go(8 * MINUTE)
        assertNull(dark.blind)
        dark.bring(dark.clock.wall.feeds[2])
        assertEquals(FeedPicture.Dark("Covered"), dark.blind)
        dark.go(9 * MINUTE)
        assertNull(dark.blind)
    }

    /** The pixels where the times stand, lane by lane. */
    private fun WallHands.times(wall: WallState): List<List<Int>> {
        val lanes =
            wall.clock.wall.feeds
                .map { lane(it.label).boundsInRoot }
        val paper = paint()
        return lanes.map { box ->
            (0 until 26).flatMap { y -> (270 until 350).map { x -> paper.getPixel(x, box.top.toInt() + y) } }
        }
    }

    private fun composed(play: () -> Unit): Set<String> {
        val names = Composed()
        Composer.setTracer(names)
        try {
            play()
        } finally {
            Composer.setTracer(null)
        }
        return names.names
    }

    /** The name of every composable that runs while this listens. */
    private class Composed : CompositionTracer {
        val names = mutableSetOf<String>()

        override fun isTraceInProgress() = true

        override fun traceEventStart(
            key: Int,
            dirty1: Int,
            dirty2: Int,
            info: String,
        ) {
            names += info
        }

        override fun traceEventEnd() = Unit
    }

    private class CountingStills(
        private val all: Map<AssetId, ImageBitmap>,
    ) : Map<AssetId, ImageBitmap> by all {
        var asked = 0

        override fun get(key: AssetId): ImageBitmap? {
            asked++
            return all[key]
        }
    }
}
