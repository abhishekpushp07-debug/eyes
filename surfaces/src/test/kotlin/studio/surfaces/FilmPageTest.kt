package studio.surfaces

import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.CompositionLocalProvider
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
import studio.media.video.api.PlaybackState
import studio.surfaces.film.FilmPage
import studio.surfaces.film.FilmPictures
import studio.surfaces.film.FilmPlaces
import studio.surfaces.film.FilmZoom
import studio.surfaces.film.LocalFilmPictures
import studio.surfaces.film.mostZoom
import studio.surfaces.film.rememberFilmPage
import studio.ui.kit.tokens.ColorTokens

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places on a small phone and frames of a made-up film.
internal class FilmPageTest : FilmHands() {
    @Test
    fun aTapStopsTheFilmAndLetsItGoOn() =
        page {
            tap(PICTURE)
            assertTrue(state.playing)
            turn(30)
            val stopped = state.frame
            assertTrue(stopped in 10..13)
            tap(PICTURE)
            assertFalse(state.playing)
            val stands = state.frame
            turn(30)
            assertEquals(stands, state.frame)
            assertEquals(PlaybackState.Paused(stands), state.playback.state.value)
        }

    @Test
    fun theNewestLineIsThereInLargeLettersAndTheStripStaysOnTheScreen() =
        page(font = 1.5f) {
            for (line in Yard.film.words.heard) {
                state.go(line.from)
                turn(3)
                val shown = nodes()
                val text = shown.single { line.text in it.label }.boundsInRoot
                val strip = shown.single { SemanticsProperties.ProgressBarRangeInfo in it.config }.boundsInRoot
                val film = shown.first { it.clickable }.boundsInRoot
                assertTrue("$text over $strip", text.bottom <= strip.top && text.height >= 24)
                assertTrue("$strip", strip.height >= 48 && strip.bottom <= FilmPhone.HIGH - 56)
                assertEquals(202f, film.height, 1f)
                assertTrue("$film over $text", film.bottom < text.top)
            }
        }

    /** The strip stands still in the middle, and what lets it run lies there too. The list is where the wall has it. */
    @Test
    fun playLiesUnderTheLineOfTheStrip() =
        page {
            val at = { name: String -> nodes().last { it.said == name }.boundsInRoot }
            assertEquals(FilmPhone.WIDE / 2f, at("Play").center.x, 1f)
            assertTrue("${at("See it as a list")}", at("See it as a list").right in 330f..350f)
        }

    @Test
    fun aFlatFilmIsAsWideAsThePhone() =
        page {
            val place = nodes().first { it.clickable }.boundsInRoot
            assertEquals(FilmPhone.WIDE.toFloat(), place.width)
            val seen = draw()
            val edges = listOf(0, FilmPhone.WIDE - 1).map { seen.getPixel(it, place.center.y.toInt()) }
            assertTrue("the page beside the film", ColorTokens.Dark.surface0.toArgb() !in edges)
        }

    @Test
    fun aHighFilmLeavesRoomForTheNewestLine() {
        val high = Yard.film.copy(size = Yard.film.size.copy(width = 1_080, height = 1_920))
        page(font = 1.5f, film = high) {
            state.go(90)
            turn(3)
            val shown = nodes()
            val film = shown.first { it.clickable }.boundsInRoot
            val text = shown.single { "at the corner" in it.label }
            assertEquals(9f / 16, film.width / film.height, 0.01f)
            assertTrue("$film", film.height > 300)
            assertEquals(text.size.height.toFloat(), text.boundsInRoot.height)
        }
    }

    @Test
    fun withoutPicturesTheStageHasAColorOfThePage() =
        filmPhone(content = {
            CompositionLocalProvider(LocalFilmPictures provides FilmPictures { null }) {
                FilmPage(rememberFilmPage(open(0), Yard.film, FilmPlaces()))
            }
        }) {
            assertEquals(ColorTokens.Dark.surface2.toArgb(), draw().stage())
        }

    @Test
    fun whoHasTheScreenReadToHimKeepsTheControls() =
        page {
            shadowOf(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java))
                .setTouchExplorationEnabled(true)
            val button = { draw().getPixel(FilmPhone.WIDE / 2 - 20, 608) }
            val there = button()
            state.toggle()
            turn(200)
            assertTrue(state.playing)
            assertEquals(there, button())
        }

    @Test
    fun theControlsLeaveAfterTwoSecondsAndComeBackWhenTheFilmStands() =
        page {
            val button = { draw().getPixel(FilmPhone.WIDE / 2 - 20, 608) }
            val there = button()
            tap(PICTURE)
            turn(100)
            assertEquals(there, button())
            turn(40)
            val gone = button()
            assertNotEquals(there, gone)
            tap(PICTURE)
            turn(20)
            assertEquals(there, button())
            turn(300)
            assertEquals(there, button())
        }

    @Test
    fun whatIsUnderTwoFingersStaysThereUntilThePixelsEnd() {
        val most = Yard.film.mostZoom(1_080f)
        assertEquals(1_920f / 1_080, most)
        assertEquals(3f, Yard.film.mostZoom(360f))
        assertEquals(1f, Yard.film.mostZoom(3_000f))
        val finger = Offset(0.7f, 0.4f)

        fun FilmZoom.under() = middle + (finger - Offset(0.5f, 0.5f)) / scale
        val near = FilmZoom().by(1.4f, finger, Offset.Zero, most)
        assertEquals(1.4f, near.scale)
        assertTrue((near.under() - finger).getDistance() < 0.001f)
        assertEquals(most, near.by(9f, finger, Offset.Zero, most).scale)
        val pushed = near.by(1f, finger, Offset(9f, 9f), most)
        assertEquals(0.5f / 1.4f, pushed.middle.x)
        assertEquals(FilmZoom(), pushed.by(0.1f, finger, Offset.Zero, most))
    }
}
