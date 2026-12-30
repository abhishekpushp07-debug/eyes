package studio.surfaces.bench

import android.os.SystemClock
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine
import studio.media.video.host.ClipSurface
import studio.surfaces.Yard
import studio.ui.phone.glass.Glass
import studio.ui.phone.glass.GlassWindow
import studio.ui.phone.glass.LocalGlass
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** A film in a page over the phone. It has not one line of its own for the phone that rings. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class GlassFilmTest {
    private val story = DoorStory(BenchFixture.bench)
    private val glass = Glass(story.session)
    private val film = FakeVideoEngine(SystemClock::uptimeMillis, 1).open(Yard.clip, ClipRole.MAIN)

    @After
    fun over() = story.close()

    @Test
    fun itStandsStillUnderACallAndGoesOnOnlyByHisHand() =
        fingerScreen({
            CompositionLocalProvider(LocalGlass provides glass) {
                GlassWindow({}) { ClipSurface(film, Modifier.fillMaxSize()) {} }
            }
        }) {
            film.play()
            pause(A_SECOND)
            assertEquals(PlaybackState.Playing, film.state.value)
            inFront(true)
            pause(A_SECOND)
            val rests = assertIs<PlaybackState.Paused>(film.state.value, "The film runs on where nobody sees it")
            inFront(false)
            pause(A_SECOND)
            assertEquals(rests, film.state.value, "Nothing goes on by itself")
            film.play()
            pause(A_SECOND)
            assertEquals(PlaybackState.Playing, film.state.value)
        }

    /** The phone sets it when it draws a call over itself. */
    private fun inFront(called: Boolean) {
        Glass::class.java.methods
            .single { it.name.startsWith("setCalled") }
            .invoke(glass, called)
    }

    private companion object {
        const val A_SECOND = 1_000L
    }
}
