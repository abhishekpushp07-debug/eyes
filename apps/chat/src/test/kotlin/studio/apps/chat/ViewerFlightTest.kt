package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.PhotoPlace
import studio.apps.chat.media.ViewerActions
import studio.apps.chat.media.ViewerDetails
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.photoBubbleView
import studio.apps.chat.media.photoViewer
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A picture is in one place at a time, and it flies back to where its message stands now. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("MagicNumber") // Pixels of the bubble and frames of the flight.
internal class ViewerFlightTest {
    private var opened by mutableStateOf<PhotoPlace?>(null)
    private val top = mutableIntStateOf(400)
    private lateinit var image: LayoutCoordinates

    @Test
    fun theBubbleIsEmptyWhileItsPictureIsAwayAndGetsItBackWhereItStandsNow() =
        show { view ->
            assertTrue(view.sees(Color.Red))
            view.press { it.config.contains(SemanticsActions.OnLongClick) }
            view.settleChat(30)
            assertFalse(view.sees(Color.Red), "The picture is seen twice")
            top.intValue = 200
            view.settleChat(2)
            view.press { it.chatLabel() == "Close" }
            var last = 0f
            repeat(30) {
                view.settleChat(1)
                if (opened != null) last = image.boundsInRoot().center.y
            }
            assertNull(opened)
            assertEquals(290f, last, 4f)
            assertTrue(view.sees(Color.Red))
        }

    private fun show(inspect: (ComposeView) -> Unit) {
        val size = IntSize(240, 180)
        val zoom = ZoomState(size, IntSize(360, 640))
        withConversation(content = {
            StudioTheme {
                opened?.let { place ->
                    photoViewer(zoom, ViewerDetails("", "", "", place), ViewerActions({ opened = null }, {})) {
                        Box(Modifier.fillMaxSize().onPlaced { image = it })
                    }
                }
                // On top here, so that the black ground of the viewer cannot hide it.
                Box(Modifier.offset(y = top.intValue.dp)) {
                    val actions = PhotoActions({ opened = it }, {})
                    photoBubbleView(PhotoBubble("", false), DpSize(240.dp, 180.dp), actions) {
                        Box(Modifier.fillMaxSize().background(Color.Red))
                    }
                }
            }
        }, check = inspect)
    }

    private fun ComposeView.press(which: (androidx.compose.ui.semantics.SemanticsNode) -> Boolean) {
        val node = chatNodes().first(which)
        assertTrue(checkNotNull(node.config[SemanticsActions.OnClick].action)())
    }

    private fun ComposeView.sees(color: Color): Boolean {
        val frame = captureChat()
        val found = (0 until frame.height step 4).any { y -> frame.getPixel(100, y) == color.toArgb() }
        frame.recycle()
        return found
    }
}
