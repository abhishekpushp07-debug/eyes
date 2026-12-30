package studio.surfaces

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.FeedExit
import studio.script.model.story.WallClock
import studio.surfaces.WallSample.SECOND
import studio.surfaces.wall.WallState
import studio.surfaces.wall.Way
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What is too small for a whole picture to notice: the marks of the ways and the row of pictures above. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Places on a page of 360 by 640.
internal class WayLookTest {
    private val state = WallState(WallSample.clock(4)).apply { go(LEAVES) }

    @Test
    fun ofTwoWaysTheOneThatWasTouchedOpensAndLooksIt() =
        hands {
            val clock = WallSample.clock(4)
            val gap = FeedExit("gap", "Gap", listOf(0.3, 0.0, 0.3, 0.08), listOf("corridor"))
            val feeds = clock.wall.feeds.map { if (it.id == "yard") it.copy(exits = it.exits + gap) else it }
            val wall = WallState(WallClock(clock.wall.copy(feeds = feeds), WallSample.films)).apply { go(LEAVES) }
            show(wall)
            assertEquals(Mark(white = 3, accent = 0), paint().mark(GAP_LINE))
            assertEquals(Mark(white = 3, accent = 0), paint().mark(DOOR_LINE))
            tap("Way out: Gap")
            pass(500)
            assertEquals(Way.Out(gap), wall.walk.now)
            assertEquals(Mark(white = 0, accent = 5), paint().mark(GAP_LINE))
            assertEquals(Mark(white = 3, accent = 0), paint().mark(DOOR_LINE))
        }

    @Test
    fun whileAWayIsOpenThereIsAPlaceForTheNextAndNothingToGive() =
        hands {
            show(state, WallSample.stills, give = {})
            assertEquals(0, paint().accents(SECOND_PLACE))
            tap("Way out: Door")
            assertTrue(paint().accents(SECOND_PLACE) > 50, "a dashed outline")
            tap("Look in Stairs")
            pass(3_000)
            assertEquals(0, paint().accents(SECOND_PLACE))
            val after = setOf("This is my answer", "Take off the last")
            assertEquals(after, nodes().map { it.said }.filter { it in after }.toSet())
            tap("Way out: Upstairs")
            assertFalse(nodes().any { it.said in after }, "the way is not at its end")
        }

    @Test
    fun aPictureOfTheRowStaysAtTheMomentHeWasLeft() =
        hands {
            show(state, WallSample.stills)
            tap("Way out: Door")
            val left = paint().part(FIRST_PLACE)
            tap("Look in Stairs")
            pass(3_000)
            state.go(100 * SECOND)
            assertEquals(left, paint().part(FIRST_PLACE))
            state.go(300 * SECOND)
            assertEquals(left, paint().part(FIRST_PLACE))
        }

    @Test
    fun theNewestPictureIsInSight() =
        hands {
            val wall = WallState(WallSample.clock(6)).apply { go(LEAVES) }
            show(wall, give = {})
            for (name in listOf("Stairs", "Corridor", "Roof")) {
                wall.walk.leave(wall.front.exits.single())
                wall.walk.choose(wall.walk.behind.single { it.label == name })
                pass(1_000)
                val newest = nodes().last { it.said == name && it.boundsInRoot.bottom < 75f && it.size.width == 54 }
                assertEquals(54f, newest.boundsInRoot.width, name)
            }
        }

    /** How many points of a mark are white and how many have the accent, from one of its sides to the other. */
    private data class Mark(
        val white: Int,
        val accent: Int,
    )

    private fun Bitmap.mark(across: Rect): Mark {
        val points = part(across)
        val brightest = points.maxOf { it shr 8 and 0xFF }
        val white = points.count { (it shr 8 and 0xFF) > brightest * 0.8 && abs(it.greener()) < 10 }
        return Mark(white, points.count { it.greener() > 30 })
    }

    private fun Bitmap.accents(box: Rect) = part(box).count { it.greener() > 30 }

    private fun Int.greener() = (this shr 8 and 0xFF) - (this shr 16 and 0xFF)

    private fun Bitmap.part(box: Rect): List<Int> =
        (box.top.toInt() until box.bottom.toInt()).flatMap { y ->
            (box.left.toInt() until box.right.toInt()).map { x -> getPixel(x, y) }
        }

    private companion object {
        const val LEAVES = 408 * SECOND
        val FIRST_PLACE = Rect(12f, 32f, 66f, 62f)
        val SECOND_PLACE = Rect(93f, 28f, 150f, 66f)
        val DOOR_LINE = Rect(340f, 187f, 360f, 188f)
        val GAP_LINE = Rect(162f, 75f, 163f, 95f)
    }
}
