package studio.surfaces

import android.graphics.Bitmap
import android.graphics.Color
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.film.FilmPage
import studio.surfaces.film.FilmPlaces
import studio.surfaces.film.rememberFilmPage
import studio.ui.kit.StudioTheme
import kotlin.math.abs

/** How the strip feels: it is under the finger from the first pixel on and stands when it is touched. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places on a small phone and frames of a made-up film. One frame is six and a half pixels.
internal class StripFingerTest : FilmHands() {
    private fun FilmPhone.drag(to: Float) {
        touch(MotionEvent.ACTION_DOWN, 200f, STRIP)
        touch(MotionEvent.ACTION_MOVE, to, STRIP)
        turn()
    }

    private fun FilmPhone.swing() {
        touch(MotionEvent.ACTION_DOWN, 300f, STRIP)
        for (x in listOf(260f, 200f, 140f)) {
            turn()
            touch(MotionEvent.ACTION_MOVE, x, STRIP)
        }
        touch(MotionEvent.ACTION_UP, 140f, STRIP)
    }

    private fun Bitmap.strip(places: IntRange) = places.map { getPixel(it, STRIP.toInt()) }

    /** A still that was made smaller for another pixel differs by a shade that nobody sees. */
    private infix fun Int.looksLike(other: Int) =
        listOf(Color::red, Color::green, Color::blue).all { shade -> abs(shade(this) - shade(other)) <= 2 }

    /** Less than what tells a drag from a tap. */
    @Test
    fun sevenPixelsAreADragAlready() =
        page {
            drag(193f)
            assertEquals(1, state.frame)
            touch(MotionEvent.ACTION_CANCEL, 193f, STRIP)
        }

    @Test
    fun withinOneFrameItFollowsTheFingerToo() =
        page {
            val before = draw()
            drag(197f)
            assertEquals(0, state.frame)
            val pairs = before.strip(203..303) zip draw().strip(200..300)
            assertTrue("$pairs", pairs.all { (was, now) -> was looksLike now })
            assertTrue("an edge lies there", before.strip(203..303).toSet().size > 1)
            touch(MotionEvent.ACTION_CANCEL, 197f, STRIP)
        }

    @Test
    fun aFingerStopsAStripThatRolls() =
        page {
            swing()
            val let = state.frame
            turn(3)
            touch(MotionEvent.ACTION_DOWN, 200f, STRIP)
            turn()
            val stands = state.frame
            assertTrue("$let to $stands", stands > let)
            turn(30)
            assertEquals(stands, state.frame)
            touch(MotionEvent.ACTION_CANCEL, 200f, STRIP)
        }

    @Test
    fun whoWantsLessMotionHasAStripThatNeitherRollsNorGlides() {
        val playback = open()
        filmPhone(content = {
            StudioTheme(reduceMotion = true) {
                FilmPage(rememberFilmPage(playback, Yard.film, FilmPlaces()).also { state = it })
            }
        }) {
            tap(Offset(180f + 78, STRIP))
            assertEquals(11, state.frame)
            swing()
            val let = state.frame
            assertTrue("$let", let > 20)
            turn(60)
            assertEquals(let, state.frame)
        }
    }
}
