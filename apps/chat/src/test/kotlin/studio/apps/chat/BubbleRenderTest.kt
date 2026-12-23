package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.BubbleInk
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.conversationBubble
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberRowLayouts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Native graphics test uses fixed sizes, colours and pixel probes.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class BubbleRenderTest {
    @Test
    fun drawingReusesMeasuredGlyphsAndReadsTintOutsideComposition() {
        val tint = mutableFloatStateOf(0f)
        val parent = mutableIntStateOf(0)
        var compositions = 0
        var measured = 0
        var bubbles = 0
        val ink = BubbleInk(Color.Blue.value.toLong(), 0, 0, 0, Color.Red.value.toLong())
        val style = BubbleStyle(BubbleSpec.corners(false, true, 1f), ink, "A sample", onComposed = { bubbles++ })
        val input = BubbleInput(1, "A sample", null, "09:00")
        withConversation(content = {
            val revision = parent.intValue
            SideEffect { compositions += revision + 1 }
            val paths = rememberBubblePaths()
            val cache =
                rememberRowLayouts(360, 0, RowCacheBudget(3, 6), style = {
                    measured++
                    TextStyle(fontSize = 16.sp)
                })
            val layout = cache.prepare(input)
            Box { conversationBubble(layout, style, paths, tint = { tint.floatValue }) }
        }) { view ->
            val original = compositions
            val initial = measured
            assertTrue(initial > 0)
            assertEquals(Color.Blue.toArgb(), view.captureChat().getPixel(25, 4))
            tint.floatValue = 1f
            view.settleChat()
            assertEquals(Color.Red.toArgb(), view.captureChat().getPixel(25, 4))
            assertEquals(original, compositions)
            parent.intValue++
            view.settleChat()
            assertTrue(compositions > original)
            assertEquals(initial, measured)
            assertEquals(1, bubbles)
        }
    }
}
