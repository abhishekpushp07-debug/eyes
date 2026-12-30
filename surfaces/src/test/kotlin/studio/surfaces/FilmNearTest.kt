package studio.surfaces

import android.view.View
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.FilmDef
import studio.surfaces.film.FilmPage
import studio.surfaces.film.FilmPlaces
import studio.surfaces.film.FilmZoom
import studio.surfaces.film.rememberFilmPage
import studio.surfaces.paper.PaperHand

/** Two real fingers on the picture. The arithmetic behind them has its own test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places on a small phone.
internal class FilmNearTest : FilmHands() {
    @Test
    fun twoFingersGoNearerToWhatLiesBetweenThemAndBack() = nearer(Yard.film)

    /** Its picture stands in the middle of the page. */
    @Test
    fun theyDoSoInASilentFilm() = nearer(Yard.film.copy(words = Yard.film.words.copy(heard = emptyList())))

    private fun nearer(film: FilmDef) {
        lateinit var view: View
        val playback = open()
        filmPhone(content = {
            view = LocalView.current
            FilmPage(rememberFilmPage(playback, film, FilmPlaces()).also { state = it })
        }) {
            val hand = PaperHand(view)
            val top = nodes().first { it.clickable }.boundsInRoot.top

            fun fingers(apart: Float) = listOf(-apart, apart).map { Offset(180f + it / 2, top + 60f) }
            hand.down(fingers(40f))
            hand.move(fingers(320f))
            hand.up()
            turn(2)
            assertEquals("as near as the film goes", 3f, state.zoom.scale)
            val between = Offset(0.5f, 60f / 202)
            assertTrue("${state.zoom}", (state.zoom.under(between, 3f) - between).getDistance() < 0.01f)
            assertFalse("two fingers are no tap", state.playing)
            hand.down(fingers(320f))
            hand.move(fingers(40f))
            hand.up()
            turn(2)
            assertEquals(FilmZoom(), state.zoom)
        }
    }
}
