package studio.surfaces

import android.graphics.Bitmap
import android.view.MotionEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.ir.Target
import studio.surfaces.WallSample.SECOND
import studio.surfaces.card.HeavyChoice
import studio.surfaces.wall.WallState
import studio.surfaces.wall.Way
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Seconds of an invented wall and moments of one movement.
internal class WayOutTest {
    private val state = WallState(WallSample.clock(4)).apply { go(LEAVES) }
    private val given = mutableListOf<Target>()

    @Test
    fun theRowOfPicturesGivesTheWayThatWasWalked() =
        hands {
            show(state, give = given::add)
            tap("$OUT Door")
            tap("Look in Stairs")
            pass(12_000)
            assertEquals(417 * SECOND - 1, state.place, "it stops at the last frame that shows him")
            assertFalse(state.playing)
            tap("$OUT Upstairs")
            tap("Look in Corridor")
            assertEquals(emptyList(), given)
            press(HeavyChoice.HOLD_MS + 100)
            assertEquals(listOf(way("yard", "stairs", "corridor")), given)
        }

    @Test
    fun aShortHoldGivesNothingAndASecondTouchGivesIt() =
        hands {
            state.walk.leave(
                state.front.exits
                    .single(),
            )
            state.walk.choose(state.walk.behind.last())
            show(state, give = given::add)
            press(HeavyChoice.HOLD_MS / 2)
            assertEquals(emptyList(), given)
            pass(HeavyChoice.HOLD_MS * 2)
            assertEquals(emptyList(), given)
            tap("Confirm")
            assertEquals(listOf(way("yard", "gate")), given)
        }

    @Test
    fun aQuestionNobodyAnsweredIsGoneWithTheNextTouch() =
        hands {
            state.walk.leave(
                state.front.exits
                    .single(),
            )
            state.walk.choose(state.walk.behind.first())
            show(state, give = given::add)
            tap(GIVE)
            find("Confirm")
            tap(WallHands.QUESTION)
            tap(GIVE)
            assertEquals(emptyList(), given, "it has to be asked again")
            state.walk.leave(
                state.front.exits
                    .single(),
            )
            state.walk.choose(state.walk.behind.last())
            tap(GIVE)
            assertEquals(emptyList(), given, "another answer was never asked about")
            tap("Confirm")
            assertEquals(listOf(way("yard", "stairs", "gate")), given)
        }

    @Test
    fun onlyTheCamerasBehindTheWayCanBeChosen() =
        hands {
            show(state)
            state.toggle()
            state.walk.leave(
                state.front.exits
                    .single(),
            )
            assertFalse(state.playing, "his moment is not lost")
            assertEquals(LEAVES, state.place)
            assertTrue(SemanticsProperties.Disabled in find("Corridor").config)
            tap("Corridor")
            state.walk.choose(state.clock.wall.feeds[2])
            assertEquals("yard", state.front.id)
            tap("$OUT Door")
            assertEquals(Way.None, state.walk.now)
            tap("Gate")
            assertEquals("gate", state.front.id)
            assertEquals(emptyList(), state.walk.trail.steps)
        }

    @Test
    fun takenBackHeStandsWhereHeWasLeft() =
        hands {
            show(state, give = given::add)
            tap("$OUT Door")
            tap("Look in Gate")
            pass(3_000)
            tap("Take off the last")
            assertEquals("yard", state.front.id)
            assertEquals(LEAVES, state.place)
            assertEquals(null, state.walk.trail.answer)
        }

    @Test
    fun everyWayLiesAtItsEdgeAndACameraBelowComesIntoSight() {
        val wall = WallState(WallSample.clock(6)).apply { bring(clock.wall.feeds[2]) }
        hands {
            show(state)
            val door = find("$OUT Door").boundsInRoot
            assertEquals(Rect(312f, 136f, 360f, 238f), door)
            show(wall)
            val hatch = find("$OUT Hatch").boundsInRoot
            assertEquals(Rect(108f, 75f, 216f, 123f), hatch)
            tap("$OUT Hatch")
            pass(500)
            tap("Look in Roof")
            assertEquals("roof", wall.front.id)
        }
    }

    @Test
    fun aMinuteWithoutAnybodyIsHurriedThroughAndSaysSo() =
        hands {
            show(state)
            tap("$OUT Door")
            tap("Look in Gate")
            pass(200)
            assertFalse(state.hurrying, "it runs like life while the picture comes")
            assertTrue(state.place < LEAVES + 300)
            pass(500)
            assertTrue(state.hurrying)
            pass(3_000)
            assertEquals(LEAVES + 60 * SECOND, state.place)
            assertFalse(state.hurrying || state.playing)
        }

    /** Until somebody is seen, or a minute is over, no word on the page tells the right camera from the wrong one. */
    @Test
    fun theWrongCameraIsNotGivenAway() {
        val told =
            listOf("Stairs", "Gate").map { name ->
                val wall = WallState(WallSample.clock(4)).apply { go(LEAVES) }
                val words = mutableListOf<List<String>>()
                hands {
                    show(wall, give = given::add)
                    tap("$OUT Door")
                    tap("Look in $name")
                    repeat(20) {
                        val said = nodes().map { it.said.replace(name, "-") }
                        words += said.filterNot { it == "Stairs" || it == "Gate" || OUT in it }.sorted()
                    }
                }
                words
            }
        assertEquals(told.first(), told.last())
    }

    /** The strip beside the line says as little as the words: the same dark in both cameras until somebody is seen. */
    @Test
    fun theStripDoesNotTellFirst() {
        val right = strips("Stairs")
        val wrong = strips("Gate")
        val waited = right.takeWhile { it.first < 409 * SECOND }
        assertTrue(waited.size in 30..60, "${waited.size} frames")
        assertEquals(waited.map { it.second }, wrong.take(waited.size).map { it.second })
        assertEquals(
            1,
            waited
                .last()
                .second
                .toSet()
                .size,
            "one dark",
        )
        assertTrue(right[waited.size + 1].second.toSet().size > 9, "as always from the moment he is seen")
        assertEquals(1, wrong[59].second.toSet().size, "still dark: nobody was seen")
        assertTrue(
            wrong
                .last()
                .second
                .toSet()
                .size > 9,
            "a finger brings it back",
        )
    }

    /** Place and strip of sixty frames after the choice, and of one after a touch. */
    private fun strips(name: String): List<Pair<Long, List<Int>>> {
        val wall = WallState(WallSample.clock(4)).apply { go(LEAVES) }
        val strips = mutableListOf<Pair<Long, List<Int>>>()
        hands {
            show(wall, WallSample.stills, give = given::add)
            tap("$OUT Door")
            tap("Look in $name")
            repeat(60) { strips += paint().besideTheLine().let { wall.place to it } }
            tap("Pause")
            strips += wall.place to paint().besideTheLine()
        }
        return strips
    }

    @Test
    fun theMovementAsPictures() {
        film("way-right", "Stairs", TEN, reduced = false)
        film("way-empty", "Gate", TEN, reduced = false)
        film("way-reduced", "Stairs", listOf(100L, 60, 2_000), reduced = true)
    }

    /** Touches the way out, waits, touches the camera, and puts what stood on the screen side by side. */
    private fun film(
        name: String,
        into: String,
        steps: List<Long>,
        reduced: Boolean,
    ) {
        val wall = WallState(WallSample.clock(4)).apply { go(LEAVES) }
        val pictures = mutableListOf<Bitmap>()
        hands {
            show(wall, WallSample.stills, reduced, give = given::add)
            if (steps.size > 3) pictures += paint()
            tap("$OUT Door")
            val before = if (steps.size > 3) 2 else 1
            for ((index, ms) in steps.withIndex()) {
                if (index == before) tap("Look in $into")
                pass(ms)
                pictures += paint()
            }
        }
        val across = minOf(5, pictures.size)
        val rows = pictures.chunked(across)
        val size = ShotConfig.PhoneSmall.copy(360 * across, 640 * rows.size, dark = true)
        Shot.capture(name, size) {
            Column { for (row in rows) Row { for (picture in row) Image(picture.asImageBitmap(), null) } }
        }
    }

    private fun Bitmap.besideTheLine(): List<Int> =
        (290 until 320 step 3).flatMap { y -> (184 until 360 step 4).map { x -> getPixel(x, y) } }

    private fun WallHands.press(ms: Long) {
        val at = find(GIVE).boundsInRoot.center
        touch(MotionEvent.ACTION_DOWN, at)
        pass(ms)
        touch(MotionEvent.ACTION_UP, at)
        pass(WallHands.FRAME)
    }

    private fun way(vararg feeds: String): Target = Target.Sequence(feeds.map { Target.Hotspot(AssetId("north"), it) })

    private companion object {
        const val OUT = "Way out:"
        const val GIVE = "This is my answer"
        const val LEAVES = 408 * SECOND
        val TEN = listOf(60L, 200, 60, 100, 100, 300, 1_000, 2_000, 3_000)
    }
}
