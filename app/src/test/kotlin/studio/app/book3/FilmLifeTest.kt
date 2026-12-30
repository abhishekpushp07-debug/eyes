package studio.app.book3

import android.content.ComponentCallbacks2
import android.graphics.SurfaceTexture
import android.view.Surface
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.FrameApp
import studio.app.PhoneFeedback
import studio.app.PhonePlayback
import studio.app.RootHost
import studio.app.RootState
import studio.kernel.AssetId
import studio.kernel.TitleId
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.script.model.pack.TitlePack
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * The one player as PlayPhone gets it, with the films of the installed title `p54`. Everything is the app's own down to
 * ExoPlayer and the bytes in the pack. Only the decoder is a stand-in.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class)
@Suppress("MagicNumber") // Bytes of memory and frames of one film.
internal class FilmLifeTest {
    @get:Rule val frames = ActivityFrames()
    private var there by mutableStateOf(true)
    private lateinit var video: VideoEngine

    @Test
    fun aPhoneThatCanMovesTheFilmOfItsTitle() =
        phone {
            assertEquals(1, video.decoders.value)
            val film = film("street")
            film.play()
            until("a moving picture") { film.live.value && film.frame() > 20 }
        }

    @Test
    fun aPhoneWithLittleMemoryCountsOnInStills() =
        phone(bytes = 1_000_000_000) {
            assertEquals(0, video.decoders.value)
            val film = film("street")
            film.play()
            repeat(120) { pass() }
            assertFalse(film.live.value)
            assertTrue(film.frame() > 20, "${film.frame()}")
        }

    @Test
    fun aStrongPhoneMovesTwoFilmsAndTheWeakestTierOne() {
        phone(bytes = 8_000_000_000, tier = DeviceTier.HIGH) { assertEquals(2, video.decoders.value) }
        phone(bytes = 8_000_000_000, tier = DeviceTier.LOW) { assertEquals(1, video.decoders.value) }
    }

    /** Another app may want the decoder now. When he comes back the film stands where he left it. */
    @Test
    fun theBackgroundGivesTheDecoderBackAndTheFilmWaits() =
        phone { owner ->
            val film = film("street")
            film.play()
            until("a moving picture") { film.live.value && film.frame() > 5 }
            owner.pause().stop()
            assertFalse(film.live.value, "the decoder is still held")
            val left = assertIs<PlaybackState.Paused>(film.state.value)
            repeat(30) { pass() }
            owner.start().resume()
            until("the picture again") { film.live.value }
            assertEquals(left, film.state.value)
        }

    /** Phones since Android 14 say neither. Older ones do, and they are the small ones. */
    @Suppress("DEPRECATION")
    @Test
    fun shortMemoryTakesTheDecoderUntilHePressesPlay() =
        phone {
            val film = film("street")
            film.play()
            until("a moving picture") { film.live.value }
            app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
            assertTrue(film.live.value, "nobody is short of memory yet")
            for (old in listOf(true, false)) {
                if (old) app.onLowMemory() else app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
                assertFalse(film.live.value)
                assertEquals(PlaybackState.Playing, film.state.value, "it goes on in stills")
                film.play()
                until("the picture again") { film.live.value }
            }
        }

    /** A page can forget its film. The phone does not. */
    @Test
    fun withThePhoneEveryFilmIsClosed() =
        phone {
            val film = film("street")
            film.play()
            until("a moving picture") { film.live.value }
            there = false
            repeat(3) { pass() }
            assertFalse(film.live.value)
            film.play()
            assertIs<PlaybackState.Paused>(film.state.value, "nobody can start it any more")
        }

    /** An update may put another film under the same name while the old story is still open. */
    @Test
    fun aFilmThatIsNotTheOneOfThisTitleIsNotShown() =
        phone(change = { it.copy(assets = it.assets + ("street" to it.assets.getValue("yard"))) }) {
            val film = film("street")
            until("a refusal") { film.state.value is PlaybackState.Failed }
        }

    private val app get() = RuntimeEnvironment.getApplication() as FrameApp

    private fun film(name: String): ClipPlayback =
        video
            .open(ClipRef(AssetId(name), hasSmall = true, hasLarge = false, frameCount = 150, fps = 15))
            .also { it.attach(Surface(SurfaceTexture(0))) }

    /** The player reads and decodes on a thread of its own. The clock only moves here. */
    private fun pass() {
        frames.step()
        Thread.sleep(1)
    }

    private fun until(
        what: String,
        done: () -> Boolean,
    ) {
        repeat(4_000) {
            if (done()) return
            pass()
        }
        error("$what never came")
    }

    private fun phone(
        bytes: Long = 4_000_000_000,
        tier: DeviceTier = DeviceTier.STANDARD,
        change: (TitlePack) -> TitlePack = { it },
        play: (ActivityController<ComponentActivity>) -> Unit,
    ) {
        phoneWithDecoder(bytes)
        val host = RootHost(app.graph, CoroutineScope(SupervisorJob() + app.tasks.dispatchers.main), null)
        host.start(null)
        host.onStart()
        until("the library") { host.startup.value != null }
        host.open(TitleId("p54"))
        until("the title") { host.state.value is RootState.InTitle && host.title.value != null }
        val session = assertIs<RootState.InTitle>(host.state.value).session
        val source = PhonePlayback(session, change(checkNotNull(host.title.value)))
        var now: VideoEngine? = null
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            owner.get().setContent {
                PhoneFeedback(host) {
                    CompositionLocalProvider(LocalDeviceTier provides tier) {
                        if (there) now = P54Wiring.rememberVideo(host, source)
                    }
                }
            }
            until("the player") { now != null }
            video = checkNotNull(now)
            play(owner)
            host.destroy(finishing = true)
            pass()
        }
    }
}
