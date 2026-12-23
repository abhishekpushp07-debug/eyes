package studio.apps.chat

import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.PixelSize
import studio.apps.chat.timeline.TextBounds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Geometry inputs to the screenshot matrix, before a renderer supplies token colours.
@Suppress("MagicNumber")
class BubbleShotsTest {
    @Test
    fun nameAndTailVariantsKeepGlyphsInsideTheShape() {
        val options = listOf(false, true)
        for (outgoing in options) {
            for (last in options) {
                val corners = BubbleSpec.corners(outgoing, last, 1f)
                assertEquals(last, corners.bottomLeft != corners.bottomRight)
                for (named in options) verifyExtents(named)
            }
        }
    }

    private fun verifyExtents(named: Boolean) {
        val name = if (named) PixelSize(100, 16) else PixelSize(0, 0)
        val meta = PixelSize(30, 12)
        for (body in listOf(PixelSize(40, 20), PixelSize(140, 80))) {
            val layout = BubbleSpec.measure(TextBounds(body, body.width, 20), name, meta, 160, 1f)
            assertTrue(layout.name.y + name.height <= layout.body.y)
            assertTrue(layout.body.x + body.width <= layout.size.width)
            assertTrue(layout.meta.x + meta.width <= layout.size.width)
            assertTrue(layout.meta.y + meta.height <= layout.size.height)
            assertEquals(body.width < 140, layout.sharedLine)
        }
    }
}
