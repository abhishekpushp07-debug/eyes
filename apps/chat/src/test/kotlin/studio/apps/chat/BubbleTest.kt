package studio.apps.chat

import studio.apps.chat.timeline.Bubble
import studio.apps.chat.timeline.BubbleCanvas
import studio.apps.chat.timeline.BubbleInk
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubblePaths
import studio.apps.chat.timeline.BubbleShape
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.PixelOffset
import studio.apps.chat.timeline.PixelSize
import studio.apps.chat.timeline.PreparedBubble
import studio.apps.chat.timeline.TextBounds
import studio.apps.chat.timeline.TimeMark
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

// Pixel and packed-colour literals distinguish every recorded operation.
@Suppress("MagicNumber")
class BubbleTest {
    @Test
    fun highlightOnlyAddsAnOverlayAndReusesTheOriginalOutline() {
        var builds = 0
        val paths =
            BubblePaths(4) { shape ->
                builds++
                shape
            }
        val shape = BubbleShape(layout.size, BubbleSpec.corners(false, true, 1f))
        val path = paths.outline(shape)
        assertSame(path, paths.outline(shape.copy()))
        val bubble = Bubble(prepared, path, BubbleInk(1, 2, 3, 4, 5))
        val canvas = Trace()
        bubble.draw(canvas, 0f)
        val strokes = listOf("1 1.0", "Name 2", "Text 3", "Clock $clock", "12:00 4")
        assertEquals(strokes, canvas.strokes.toList())
        canvas.strokes.clear()
        bubble.draw(canvas, 0.5f)
        assertEquals(strokes + "5 0.5", canvas.strokes.toList())
        assertEquals(1, builds)
    }

    /** While its words change, a bubble is larger or smaller than they are. */
    @Test
    fun theSmallPrintKeepsToTheLowerCornerAndTheWordsToTheTop() {
        val canvas = Trace()
        val bubble =
            Bubble(prepared, BubbleShape(layout.size, BubbleSpec.corners(false, true, 1f)), BubbleInk(1, 2, 3, 4, 5))
        bubble.words(canvas, layout.size)
        val before = canvas.places.toMap()
        bubble.words(canvas, PixelSize(layout.size.width + 30, layout.size.height + 40))
        val moved =
            canvas.places.mapValues { (glyphs, at) ->
                before.getValue(glyphs).let { at.x - it.x to at.y - it.y }
            }
        assertEquals(mapOf("Name" to (0 to 0), "Text" to (0 to 0), "Clock" to (30 to 40), "12:00" to (30 to 40)), moved)
    }

    private val clock = PixelOffset(80, 32)
    private val input = BubbleInput(1, "Text", "Name", "12:00", mark = TimeMark.TYPED)
    private val layout =
        BubbleSpec
            .measure(TextBounds(PixelSize(50, 20), 50, 20), PixelSize(60, 16), PixelSize(40, 14), 140, 1f)
            .copy(clock = clock)
    private val prepared = PreparedBubble(input, layout, input.body, input.name, input.meta)

    private class Trace : BubbleCanvas<BubbleShape, String> {
        val strokes = mutableListOf<String>()
        val places = mutableMapOf<String, PixelOffset>()

        override fun fill(
            path: BubbleShape,
            color: Long,
            alpha: Float,
        ) {
            strokes.add("$color $alpha")
        }

        override fun text(
            glyphs: String,
            position: PixelOffset,
            color: Long,
        ) {
            strokes.add("$glyphs $color")
            places[glyphs] = position
        }

        override fun clock(position: PixelOffset) {
            strokes.add("Clock $position")
            places["Clock"] = position
        }
    }
}
