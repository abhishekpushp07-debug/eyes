package studio.app.book3

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.FrameApp
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.AssetRef
import studio.ui.phone.plugin.PhoneClip
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoSlot
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // A clock at nothing and one decoder.
internal class P54WiringTest {
    @get:Rule val frames = ActivityFrames()
    private var now = 0L
    private val engine = FakeVideoEngine({ now }, decoders = 1)
    private val posters = Posters()
    private val clip = PhoneClip(AssetRef("yard", "clip", false), AssetRef("yard-poster", "img", false), FRAMES, FPS)

    /** A conversation full of films costs a phone nothing until one of them moves. */
    @Test
    fun aFilmIsOpenOnlyWhileItsPageLetsItMove() {
        var running by mutableStateOf(false)
        var here by mutableStateOf(true)
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val slot = FilmSlot(engine, posters)
            owner.get().setContent {
                Box(Modifier.size(SIDE.dp)) { if (here) slot.Clip(clip, running, Modifier.size(SIDE.dp), "The yard") }
            }
            frames.step()
            assertNull(engine.at(ClipRole.MAIN))
            assertEquals(listOf<String?>("The yard"), posters.said.distinct())
            running = true
            frames.step()
            assertEquals(PlaybackState.Playing, engine.at(ClipRole.MAIN)?.state?.value)
            running = false
            frames.step()
            assertNull(engine.at(ClipRole.MAIN))
            running = true
            frames.step()
            here = false
            frames.step()
            assertNull(engine.at(ClipRole.MAIN))
        }
    }

    private class Posters : PhotoSlot {
        val said = mutableListOf<String?>()

        @Composable
        override fun Image(
            asset: PhoneImage,
            sizePx: IntSize,
            modifier: Modifier,
            contentDescription: String?,
        ) {
            said += contentDescription
        }

        override fun prefetch(
            asset: AssetRef,
            sizePx: IntSize,
        ): Unit = Unit

        override fun thumbnailSize(bounds: IntSize): IntSize = bounds

        override fun viewerSize(
            window: IntSize,
            source: IntSize,
        ): IntSize = window

        override suspend fun prefetchViewer(
            asset: AssetRef,
            sizePx: IntSize,
        ): Unit = Unit
    }

    private companion object {
        const val FRAMES = 250
        const val FPS = 25
        const val SIDE = 200
    }
}
