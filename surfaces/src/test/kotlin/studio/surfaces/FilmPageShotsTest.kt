package studio.surfaces

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.media.video.api.ClipRole
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.Words
import studio.surfaces.film.FilmPage
import studio.surfaces.film.FilmPageState
import studio.surfaces.film.FilmPlace
import studio.surfaces.film.FilmZoom
import studio.surfaces.film.LocalFilmPictures
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** Without a decoder in all of them, because a window has no picture here: what stands is what a poor phone shows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames of a made-up film.
internal class FilmPageShotsTest {
    private fun looks(draw: (ShotConfig) -> Unit) {
        for (dark in listOf(true, false)) {
            for (font in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) draw(ShotConfig(360, 640, dark, font))
        }
    }

    private fun film(
        frame: Int,
        zoom: FilmZoom = FilmZoom(),
    ): FilmPageState {
        val engine = FakeVideoEngine(SystemClock::uptimeMillis, 0)
        return FilmPageState(engine.open(Yard.clip, ClipRole.MAIN), Yard.film, FilmPlace(frame, zoom))
    }

    @Composable
    private fun Page(state: FilmPageState) = FilmPage(state, above = { Text(QUESTION) })

    private fun standing(
        name: String,
        make: () -> FilmPageState,
    ) = looks { config ->
        Shot.capture("film-$name", config) {
            StudioTheme(dark = config.dark, reduceMotion = true) {
                CompositionLocalProvider(
                    LocalFilmPictures provides Yard.pictures,
                    LocalStudioLexicon provides Words.of("en"),
                ) {
                    Page(remember { make() })
                }
            }
        }
    }

    @Test
    fun standingOnTheLongestLine() = standing("standing") { film(131) }

    @Test
    fun lookedAtFromNear() = standing("near") { film(200, FilmZoom(2.2f, Offset(0.3f, 0.4f))) }

    /** Drawn after three seconds of play: a page that waits for a running film to rest waits for its end. */
    @Test
    fun runningWithoutItsControls() =
        looks { config ->
            lateinit var seen: Bitmap
            val state = film(14)
            filmPhone(config.fontScale, config.dark, {
                LaunchedEffect(state) { state.follow() }
                Page(state)
            }) {
                state.toggle()
                // By the frame, not by the clock: how long a turn takes here depends on which tests ran before.
                repeat(250) { if (state.frame < 88) turn() }
                assertEquals(88, state.frame)
                seen = draw()
            }
            Shot.capture("film-running", config) { Image(seen.asImageBitmap(), null) }
        }
}

/** The words of a writer, as they come out of a pack. */
private const val QUESTION = "When does the van stand at the gate?"
