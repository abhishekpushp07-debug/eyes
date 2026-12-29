package studio.apps.social

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.live.LiveTime
import studio.apps.social.live.liveStage
import studio.engine.director.TimePolicy
import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.fake.FakeVideoEngine
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.ViewFrames
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val FPS = 24
private const val FRAMES = 120 * FPS
private const val ASKED = "Are you watching this?"
private const val SAID = "\"Can you see me?\""

/** The stage of a live room, in the hand. The films of these tests have no decoder, so the still of each frame is drawn. */
@Suppress("MagicNumber") // Seconds of one film and the sizes of a page.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LiveStageTest {
    private val clip = ClipRef(AssetId("film/ann"), hasSmall = true, hasLarge = false, FRAMES, FPS)
    private val video = FakeVideoEngine(SystemClock::elapsedRealtime)
    private val nine = StoryInstant(1_260)
    private val film get() = video.at(ClipRole.MAIN)

    private fun live(leftMs: Long = 120_000) =
        LiveTime(
            TimePolicy.Span(120_000, leftMs, nine + 10, nine, SystemClock.elapsedRealtime() + leftMs),
            TimePolicy.Standard,
            nine,
        )

    @Test
    fun whoeverComesBackSeesTheRoomAsItIsNow() {
        val frames = ViewFrames()
        val inFront = mutableStateOf(true)
        val time = live()

        fun shows(second: Int) {
            val at = film?.frame() ?: -1
            assertTrue(abs(at - second * FPS) <= FPS / 2, "$second is not ${at / FPS.toFloat()}")
        }
        frames.mount { view ->
            view.setContent { if (inFront.value) liveStage(video, clip, time) { still(it) } }
            frames.advance(30_000)
            shows(30)
            inFront.value = false
            frames.advance(40_000)
            assertNull(film, "Nobody looks, nothing decodes")
            inFront.value = true
            frames.advance(100)
            shows(70)
            film?.pause()
            frames.advance(5_000)
            shows(75)
        }
        assertNull(film)
    }

    @Test
    fun withFilm() = shot("live-film", ShotConfig.PhoneTall.copy(dark = true)) { room(video) }

    @Test
    fun withoutFilm() = shot("live-still", ShotConfig.PhoneTall.copy(dark = true)) { room(null) }

    @Test
    fun smallOverAChat() =
        shot("live-small", ShotConfig.PhoneTall) {
            page {
                repeat(6) { Text(ASKED) }
                stage(video, Modifier.width(160.dp).align(Alignment.End))
            }
        }

    @Composable
    private fun room(engine: FakeVideoEngine?) =
        page {
            stage(engine, Modifier.fillMaxWidth())
            Text(SAID)
        }

    @Composable
    private fun stage(
        engine: FakeVideoEngine?,
        modifier: Modifier,
    ) = liveStage(engine, clip, live(75_000), modifier.aspectRatio(16f / 9f)) { still(it) }

    @Composable
    private fun page(content: @Composable ColumnScope.() -> Unit) =
        Column(
            Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space16),
            Arrangement.spacedBy(Studio.dimens.space16),
            content = content,
        )

    /** A sun that crosses the window once from the first picture to the last. */
    @Composable
    private fun still(frame: () -> Int) {
        val sky = Studio.colors.surface1
        val sun = Studio.colors.accent
        Canvas(Modifier.fillMaxSize().background(sky)) {
            drawCircle(sun, size.height / 8, Offset(size.width * frame() / FRAMES, size.height / 2))
        }
    }

    private fun shot(
        name: String,
        config: ShotConfig,
        content: @Composable () -> Unit,
    ) = Shot.capture(name, config) { StudioTheme(dark = config.dark, content = content) }

    @Test
    fun aRoomWithoutAnEngineStandsAtItsFirstPicture() {
        val frames = ViewFrames()
        var seen = -1
        frames.mount { view ->
            view.setContent { liveStage(null, clip, live()) { frame -> seen = frame() } }
            frames.advance(5_000)
        }
        assertEquals(0, seen)
    }
}
