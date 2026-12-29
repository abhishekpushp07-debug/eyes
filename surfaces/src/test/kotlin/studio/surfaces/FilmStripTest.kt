package studio.surfaces

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.MotionEvent
import android.view.Surface
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakePlayback
import studio.media.video.fake.FakeVideoEngine
import studio.media.video.host.rules.WindowPicture
import studio.script.model.story.FilmDef
import studio.surfaces.film.FilmPage
import studio.surfaces.film.FilmPageState
import studio.surfaces.film.FilmPictures
import studio.surfaces.film.FilmPlaces
import studio.surfaces.film.FilmZoom
import studio.surfaces.film.LocalFilmPictures
import studio.surfaces.film.mostZoom
import studio.surfaces.film.rememberFilmPage
import studio.ui.kit.tokens.ColorTokens

/** The strip under a finger: what it shows, and what it does to the film. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places on a small phone and frames of a made-up film.
internal class FilmStripTest : FilmHands() {
    @Test
    fun theFirstMoveAnywhereOnTheStripIsSeenInTheSameTurnOfTheScreen() {
        for (x in listOf(100f, 180f, 356f)) {
            val film = Late(open().apply { attach() })
            page(film) {
                turn(5)
                touch(MotionEvent.ACTION_DOWN, x, STRIP)
                touch(MotionEvent.ACTION_MOVE, x - 90f, STRIP)
                turn()
                assertEquals(13, film.frame())
                assertEquals(Yard.color(1), draw().stage())
            }
        }
    }

    @Test
    fun betweenTwoPicturesThereIsNeverABlackOrAnOldOne() {
        val film = Late(open().apply { attach() })
        page(film) {
            turn(5)
            val window = draw().stage()
            touch(MotionEvent.ACTION_DOWN, 350f, STRIP)
            var x = 350f
            while (x > 10f) {
                x -= 40f
                touch(MotionEvent.ACTION_MOVE, x, STRIP)
                turn()
                if (state.frame < 12) continue
                assertEquals(Yard.color(state.frame / 12), draw().stage())
            }
            turn(100)
            assertEquals(Yard.color(state.frame / 12), draw().stage())
            film.pictured = state.frame
            turn(2)
            assertEquals(Yard.color(state.frame / 12), draw().stage())
            turn(2)
            assertEquals(window, draw().stage())
            assertNotEquals(window, Yard.color(state.frame / 12))
        }
    }

    /** Between two lines that are heard, because words are composed when others come. */
    @Test
    fun aStripThatIsDraggedOverTenThousandPlacesComposesThePageOnce() =
        page {
            touch(MotionEvent.ACTION_DOWN, 350f, STRIP)
            touch(MotionEvent.ACTION_MOVE, 250f, STRIP)
            turn(120)
            val before = composed
            val seen = mutableSetOf<Int>()
            repeat(10_000) { at ->
                val swing = (at % 340).let { if (it < 170) it else 340 - it }
                touch(MotionEvent.ACTION_MOVE, 250f - swing, STRIP)
                turn()
                seen += state.frame
            }
            assertEquals((15..41).toSet(), seen)
            assertEquals(before, composed)
        }

    @Test
    fun aTapOnTheStripBringsWhatWasTouchedUnderTheLine() =
        page {
            tap(Offset(180f + 78 * 2, STRIP))
            turn(20)
            assertEquals(23, state.frame)
            tap(Offset(180f - 78, STRIP))
            turn(20)
            assertEquals(11, state.frame)
        }

    @Test
    fun aHandOnTheStripStopsTheFilmWhereItIs() =
        page {
            tap(PICTURE)
            turn(60)
            assertTrue(state.playing)
            val seen = state.frame
            touch(MotionEvent.ACTION_DOWN, 90f, STRIP)
            turn(60)
            assertFalse(state.playing)
            assertTrue("$seen, then ${state.frame}", state.frame - seen <= 1)
            touch(MotionEvent.ACTION_CANCEL, 90f, STRIP)
        }

    @Test
    fun aStripThatRollsGivesWayToTheFilm() =
        page {
            fun swing() {
                touch(MotionEvent.ACTION_DOWN, 300f, STRIP)
                for (x in listOf(260f, 200f, 140f)) {
                    turn()
                    touch(MotionEvent.ACTION_MOVE, x, STRIP)
                }
                touch(MotionEvent.ACTION_UP, 140f, STRIP)
            }
            swing()
            val let = state.frame
            turn(200)
            assertTrue("$let to ${state.frame}", state.frame > let + 20)
            state.go(0)
            swing()
            turn(3)
            tap(PICTURE)
            assertTrue(state.playing)
            turn(60)
            assertTrue(state.playing)
        }
}
