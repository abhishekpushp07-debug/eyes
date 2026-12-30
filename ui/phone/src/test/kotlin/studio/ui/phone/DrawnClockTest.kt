package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.TimePolicy
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.phone.clock.FuseLine
import studio.ui.phone.clock.LocalStretch
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.statusBar
import studio.ui.testkit.ViewFrames
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What stands on the glass. A thin line is lost in the tolerance of a picture, so its pixels are read here. */
@Suppress("MagicNumber") // Tenths of a time and a story minute.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class DrawnClockTest {
    private val frames = ViewFrames()

    @Test
    fun theLineEndsWhereTheTimeDoes() {
        val left = mutableStateOf(FULL_MS)
        show({ FuseLine(TimePolicy.Deadline(QUESTION, FULL_MS, left.value, null)) }) { view ->
            for (tenth in listOf(10, 8, 5, 3, 1)) {
                left.value = FULL_MS * tenth / 10
                frames.advance(A_FRAME)
                val end = view.columns().last() / view.width.toFloat()
                assertTrue(abs(end - tenth / 10f) < NEAR, "$tenth tenths are left, and the line ends at $end")
            }
        }
    }

    /** The minute goes round the clock of the phone itself, not only in a picture of it. */
    @Test
    fun theClockOfThePhoneWearsTheRing() {
        val now = StoryInstant(1_267)
        val half = TimePolicy.Span(totalMs = 60_000, remainingMs = 30_000, endsAt = now + 1, startsAt = now)
        val stretch = mutableStateOf<TimePolicy.Span?>(null)
        show({
            CompositionLocalProvider(LocalStretch provides stretch.value) {
                val ink = Studio.type.meta.copy(color = Studio.colors.onSurfaceHigh)
                statusBar(mutableStateOf(now), StatusProfile("Mira", 72, now), ink, Modifier) {}
            }
        }) { view ->
            val bare = view.columns().first()
            stretch.value = half
            frames.advance(A_FRAME)
            val worn = view.columns()
            stretch.value = null
            frames.advance(A_FRAME)
            assertEquals(bare, view.columns().first())
            assertTrue(worn.first() < bare || worn.size > view.columns().size, "Nothing goes round the clock")
        }
    }

    /** Every column in which something bright stands, from the left. */
    private fun ComposeView.columns(): List<Int> {
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        draw(Canvas(picture))
        return (0 until width).filter { x -> (0 until height).any { Color.red(picture.getPixel(x, it)) > BRIGHT } }
    }

    private fun show(
        content: @Composable () -> Unit,
        check: (ComposeView) -> Unit,
    ) = frames.mount { view ->
        view.setContent {
            StudioTheme {
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) { Column { content() } }
            }
        }
        frames.advance(A_FRAME)
        check(view)
    }

    private companion object {
        const val QUESTION = 1
        const val FULL_MS = 20_000L
        const val A_FRAME = 100L
        const val BRIGHT = 170
        const val NEAR = 0.03f
    }
}
