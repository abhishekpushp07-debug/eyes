package studio.app

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.OverlayHost
import studio.ui.testkit.audit.JourneyAudit
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The audit measures a screen that stands, and there it is as strict as ever. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class UntilStillTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun aButtonOfASheetIsMeasuredWhereTheSheetComesToRest() =
        mounted({ sheet() }) { view ->
            repeat(FRAMES) { if (view.tooSmall() == NONE) frames.step() }
            assertEquals(ONE, view.tooSmall(), "On its way the edge of the window cuts it")
            frames.untilStill(view)
            assertEquals(NONE, view.tooSmall())
            assertEquals(ONE, view.buttons())
        }

    @Test
    fun aSheetThatHasNotBegunToRiseIsWaitedFor() =
        mounted({ sheet() }) { view ->
            frames.untilStill(view)
            assertEquals(ONE, view.buttons())
            assertEquals(NONE, view.tooSmall())
        }

    @Test
    fun aButtonThatIsTooSmallWhenAllStandsStillIsRed() =
        mounted({ sheet(Modifier.scale(SMALL)) }) { view ->
            frames.untilStill(view)
            assertEquals(ONE, view.tooSmall())
        }

    @Test
    fun aButtonThatComesToRestUnderTheEdgeIsRed() =
        mounted({ rising { animateTo(HALF) } }) { view ->
            frames.untilStill(view)
            assertEquals(ONE, view.tooSmall())
        }

    @Test
    fun aScreenThatNeverComesToRestIsAFault() =
        mounted({ rising { animateTo(HALF, infiniteRepeatable(tween(), RepeatMode.Reverse)) } }) { view ->
            assertFailsWith<IllegalStateException> { frames.untilStill(view) }
        }

    @Composable
    private fun sheet(modifier: Modifier = Modifier) = OverlayHost(BottomSheet("Question") { button(modifier) }, {}) {}

    @Composable
    private fun rising(move: suspend Animatable<Float, AnimationVector1D>.() -> Unit) {
        val below = remember { Animatable(FINGER.toFloat()) }
        LaunchedEffect(below) { below.move() }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            button(Modifier.graphicsLayer { translationY = below.value })
        }
    }

    @Composable
    private fun button(modifier: Modifier) = Box(modifier.size(FINGER.dp).clickable(onClickLabel = "Answer") {})

    private fun mounted(
        content: @Composable () -> Unit,
        check: (ComposeView) -> Unit,
    ) = Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
        val view = ComposeView(owner.get())
        owner.get().setContentView(view)
        view.setContent { StudioTheme(dark = true) { content() } }
        frames.step()
        check(view)
    }

    private fun View.buttons() = sliceNodes().count { it.action() != null && !it.boundsInRoot.isEmpty }

    private fun View.tooSmall(): Int {
        val audit = JourneyAudit(emptySet(), resources.configuration.fontScale)
        audit.observe("sheet", this, dark = true)
        val problems = runCatching { audit.verify(emptyMap()) }.exceptionOrNull()?.message.orEmpty()
        return problems.lines().count { " target " in it }
    }

    private companion object {
        const val FINGER = 48
        const val SMALL = 0.8f
        const val HALF = 24f
        const val FRAMES = 60
        const val NONE = 0
        const val ONE = 1
    }
}
