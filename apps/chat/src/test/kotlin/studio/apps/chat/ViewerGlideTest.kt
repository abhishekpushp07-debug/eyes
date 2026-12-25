package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.apps.chat.media.ViewerActions
import studio.apps.chat.media.ViewerDetails
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.photoViewer
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What is seen glides to the goal of a double tap, a push and a pull. With reduced motion it stands there at once. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("MagicNumber") // Pixels of the picture and frames of its way.
internal class ViewerGlideTest {
    private val middle = Offset(WIDTH / HALF, HEIGHT / HALF)

    @Test
    fun aDoubleTapAPushAndAPullGlide() =
        view(reduced = false) { view, state ->
            view.doubleTap()
            view.settleChat(4)
            val growing = view.mark().count()
            assertTrue(growing in MARK.inc()..<MARK * 2, "The picture jumped to $growing")
            view.settleChat(REST)
            assertEquals(MARK * 2, view.mark().count())
            view.push(-PUSH)
            val pushed = view.mark().first
            view.settleChat(2)
            val running = view.mark().first
            view.settleChat(REST)
            val rest = view.mark().first
            assertTrue(rest < running && running < pushed, "A push stands still: $pushed, $running, $rest")
            view.push(-PUSH)
            view.push(PULL)
            val caught = view.mark().first
            assertTrue(caught < rest, "A caught picture jumped back from $caught to $rest")
            view.settleChat(REST)
            view.doubleTap()
            view.settleChat(REST)
            view.push(PULL)
            val pulled = view.mark().first
            assertEquals(ORIGIN, state.layer.offset.y)
            assertTrue(pulled > TOP + 1, "The picture jumped back")
            view.settleChat(REST)
            assertEquals(TOP, view.mark().first)
        }

    @Test
    fun withReducedMotionThePictureStandsAtItsGoal() =
        view(reduced = true) { view, _ ->
            view.doubleTap()
            assertEquals(MARK * 2, view.mark().count())
        }

    private fun view(
        reduced: Boolean,
        inspect: (ComposeView, ZoomState) -> Unit,
    ) {
        val size = IntSize(WIDTH, HEIGHT)
        val state = ZoomState(size, size)
        withConversation(content = {
            StudioTheme(reduceMotion = reduced) {
                photoViewer(state, ViewerDetails("", "", ""), ViewerActions({}, {})) {
                    Box(Modifier.size(MARK.dp).background(Color.Red))
                }
            }
        }) { view ->
            view.settleChat(REST)
            assertEquals(TOP, view.mark().first)
            inspect(view, state)
        }
    }

    private fun ComposeView.doubleTap() {
        TimelineFinger(this, middle).lift()
        settleChat(PAUSE)
        TimelineFinger(this, middle).lift()
        settleChat(1)
    }

    private fun ComposeView.push(distance: Float) {
        val finger = TimelineFinger(this, middle)
        repeat(STEPS) { finger.moveBy(distance / STEPS) }
        finger.lift()
    }

    /** The rows of the middle column that show the picture. */
    private fun ComposeView.mark(): IntRange {
        val frame = captureChat()
        val rows = (0 until frame.height).filter { frame.getPixel(WIDTH / 2, it) == Color.Red.toArgb() }
        frame.recycle()
        return rows.first()..rows.last()
    }

    private companion object {
        const val WIDTH = 360
        const val HEIGHT = 640
        const val HALF = 2f
        const val MARK = 100
        const val TOP = 270
        const val ORIGIN = 0f
        const val PUSH = 60f
        const val PULL = 30f
        const val STEPS = 5
        const val PAUSE = 4
        const val REST = 60
    }
}
