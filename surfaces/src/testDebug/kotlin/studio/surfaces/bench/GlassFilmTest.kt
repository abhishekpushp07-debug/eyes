package studio.surfaces.bench

import android.os.SystemClock
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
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

    private val born = mutableListOf<Lifecycle.State>()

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
            glass.inFront(true)
            pause(A_SECOND)
            val rests = assertIs<PlaybackState.Paused>(film.state.value, "The film runs on where nobody sees it")
            glass.inFront(false)
            pause(A_SECOND)
            assertEquals(rests, film.state.value, "Nothing goes on by itself")
            film.play()
            pause(A_SECOND)
            assertEquals(PlaybackState.Playing, film.state.value)
        }

    /** He had stopped it himself. A call comes and goes, and it still stands at his picture. */
    @Test
    fun aFilmThatRestedStillRestsAfterTheCall() =
        fingerScreen({
            CompositionLocalProvider(LocalGlass provides glass) {
                GlassWindow({}) { ClipSurface(film, Modifier.fillMaxSize()) {} }
            }
        }) {
            film.play()
            pause(A_SECOND)
            film.pause()
            pause(A_SECOND)
            val rests = film.state.value to film.frame()
            glass.inFront(true)
            pause(A_SECOND)
            glass.inFront(false)
            pause(A_SECOND)
            assertEquals(rests, film.state.value to film.frame())
        }

    /** The film lies under another page. A call silences both, and not only the upper one. */
    @Test
    fun aFilmUnderAnotherPageStopsToo() =
        fingerScreen({
            CompositionLocalProvider(LocalGlass provides glass) {
                GlassWindow({}) { ClipSurface(film, Modifier.fillMaxSize()) {} }
                GlassWindow({}) {}
            }
        }) {
            film.play()
            pause(A_SECOND)
            glass.inFront(true)
            pause(A_SECOND)
            assertIs<PlaybackState.Paused>(film.state.value)
        }

    /** The phone builds its screen anew while a call is in front. The page under it is asleep from its first moment. */
    @Test
    fun aPageThatIsBuiltUnderACallIsAsleepFromTheStart() {
        glass.inFront(true)
        fingerScreen({
            CompositionLocalProvider(LocalGlass provides glass) {
                GlassWindow({}) {
                    val life = LocalLifecycleOwner.current.lifecycle
                    SideEffect { born += life.currentState }
                    ClipSurface(film, Modifier.fillMaxSize()) {}
                }
            }
        }) {
            pause(A_SECOND)
            assertEquals(emptyList(), born.filter { it.isAtLeast(Lifecycle.State.STARTED) }, "$born")
        }
    }

    private companion object {
        const val A_SECOND = 1_000L
    }
}
