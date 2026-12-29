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

/** He leaves a film and comes back to it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places on a small phone and frames of a made-up film.
internal class FilmReturnTest : FilmHands() {
    /** The first [visit] is over when the second begins, as when he looks something up in the conversation. */
    private fun comesBack(
        again: () -> SaveableStateRegistry,
        places: () -> FilmPlaces,
    ) {
        val zoom = FilmZoom(1.5f, Offset(0.4f, 0.6f))
        var left = 0

        fun visit(play: FilmPhone.() -> Unit) {
            val playback = open()
            val (registry, kept) = again() to places()
            filmPhone(content = {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    FilmPage(rememberFilmPage(playback, Yard.film, kept).also { state = it })
                }
            }) {
                play()
                saved = registry.performSave()
            }
            assertEquals(PlaybackState.Paused(state.frame), playback.state.value)
        }
        visit {
            state.go(100)
            state.zoom = zoom
            tap(PICTURE)
            turn(40)
            assertTrue(state.playing)
            left = state.frame
            assertTrue(left in 112..118)
        }
        visit {
            assertEquals(Yard.color(left / 12), draw().stage())
            assertEquals(left, state.frame)
            assertEquals(left, state.playback.frame())
            assertEquals(zoom, state.zoom)
            assertFalse(state.playing)
            turn(20)
            assertEquals(left, state.frame)
        }
    }

    private var saved: Map<String, List<Any?>>? = null

    @Test
    fun aVisitToTheConversationLeavesThePlaceTheZoomAndAFilmThatStands() {
        val places = FilmPlaces()
        comesBack({ SaveableStateRegistry(null) { true } }) { places }
    }

    @Test
    fun soDoesAWindowThatAndroidTookAway() = comesBack({ SaveableStateRegistry(saved) { true } }) { FilmPlaces() }
}
