package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.SendActions
import studio.apps.chat.composer.SendDisplay
import studio.apps.chat.composer.SendFlight
import studio.apps.chat.composer.SendFlow
import studio.apps.chat.composer.composer
import studio.apps.chat.composer.sendFly
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Native pixel probes follow a single transformed layer through the four requested frames.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class SendFlowShotsTest {
    @Test
    fun sharedBoundsMoveFromFieldToRealRow() {
        val clock = mutableLongStateOf(0L)
        val source = Rect(20f, 500f, 180f, 540f)
        val target = Rect(200f, 280f, 320f, 340f)
        val flight = SendFlight(1, "Sample", 0, 220)
        withConversation(content = {
            Box {
                Box(
                    Modifier
                        .offset(200.dp, 280.dp)
                        .size(120.dp, 60.dp)
                        .sendFly(flight, source, target) { clock.longValue }
                        .background(Color.Blue),
                )
            }
        }) { view ->
            for (time in listOf(0L, 70L, 140L, 220L)) {
                clock.longValue = time
                view.settleChat(1)
                val x = (100 + 160 * time / 220).toInt()
                val y = (520 - 210 * time / 220).toInt()
                val bitmap = view.captureChat()
                assertEquals(Color.Blue.toArgb(), bitmap.getPixel(x, y), "frame $time")
                val width = (0 until bitmap.width).count { bitmap.getPixel(it, y) == Color.Blue.toArgb() }
                assertTrue(width in 119..121, "Glyph layer changed width at $time ms")
            }
        }
    }

    @Test
    fun pressedButtonIsDrawnOnTheFirstFrameBeforeAcknowledgement() {
        val style = sampleComposer(false)
        val selector = mutableStateOf<ComposerState>(ComposerState.Ready("Sample"))
        val display = mutableStateOf(SendDisplay(selector.value))
        val send =
            SendFlow(selector.value, SendActions({}, {}, {}, {}, {})) {
                display.value = it
                selector.value = it.field
            }
        val actions =
            ComposerActions({ send.tap(0) }, true, pressed = {
                if (display.value.flight?.pressed(16) == true) 0.65f else 1f
            })
        withConversation(content = {
            Box { composer(selector, sampleWords, style, actions) }
        }) { view ->
            val button = view.chatNodes().single { it.chatLabel() == sampleWords.send }
            val centre = button.boundsInRoot.center
            val x = centre.x.toInt() + 12
            val y = centre.y.toInt() + 12
            assertEquals(style.accent.toArgb(), view.captureChat().getPixel(x, y))
            assertTrue(button.config[SemanticsActions.OnClick].action?.invoke() == true)
            view.settleChat(1)
            assertEquals(style.surface.toArgb(), view.captureChat().getPixel(x, y))
            assertTrue(checkNotNull(display.value.flight).fraction(16) > 0f)
        }
    }
}
