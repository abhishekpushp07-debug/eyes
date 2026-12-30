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
    private fun fingers(apart: Float) = listOf(-apart, apart).map { Offset(180f + it / 2, 60f) }

    @Test
    fun twoFingersGoNearerToWhatLiesBetweenThemAndBack() {
        lateinit var view: View
        val playback = open()
        filmPhone(content = {
            view = LocalView.current
            FilmPage(rememberFilmPage(playback, Yard.film, FilmPlaces()).also { state = it })
        }) {
            val hand = PaperHand(view)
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
