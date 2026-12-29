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

/** A page with one film, and what a test needs to put a finger on it. */
@Suppress("MagicNumber") // Places on a small phone.
internal abstract class FilmHands {
    protected fun open(decoders: Int = 1): FakePlayback {
        val engine = FakeVideoEngine(SystemClock::uptimeMillis, decoders)
        engine.open(Yard.clip, ClipRole.MAIN)
        return checkNotNull(engine.at(ClipRole.MAIN))
    }

    /** A decoder whose pictures come when the test says so. */
    protected class Late(
        film: FakePlayback,
    ) : ClipPlayback by film,
        WindowPicture {
        override var pictured: Int? = 0

        override fun detach(surface: Surface) = Unit
    }

    protected lateinit var state: FilmPageState

    protected fun page(
        playback: ClipPlayback = open(),
        font: Float = 1f,
        film: FilmDef = Yard.film,
        play: FilmPhone.() -> Unit,
    ) = filmPhone(font, content = {
        FilmPage(rememberFilmPage(playback, film, FilmPlaces()).also { state = it })
    }, play = play)

    /** The middle of the picture, away from its number. */
    protected fun Bitmap.stage() = getPixel(FilmPhone.WIDE / 2, 90)

    protected companion object {
        val PICTURE = Offset(250f, 150f)
        const val STRIP = 540f
    }
}
