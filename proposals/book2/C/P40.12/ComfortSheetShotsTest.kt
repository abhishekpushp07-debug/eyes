package studio.ui.hub

import java.awt.image.BufferedImage
import kotlin.test.*
import studio.ui.hub.comfort.*
import studio.ui.kit.jvmType
import studio.ui.kit.sampleFont

class ComfortSheetShotsTest {
    @Test fun defaultAndLargeCaptions() {
        val type = jvmType()
        val heights = listOf(1f, 1.3f).map { scale ->
            val large = scale > 1f
            val sheet = ComfortSheet({ false }, GuideChoice.Full, if (large) "N" else null) { error("paint") }
            val view = checkNotNull(sheet.view(scale, large, false))
            val rows = view.lines("Sample message")
            assertEquals(if (large) "N" else "You can change these in Settings.", rows[rows.lastIndex - 1])
            assertEquals("Begin", rows.last())
            val blocks = rows.map { type.text(it, 288, view.sampleScale) }
            val image = BufferedImage(320, blocks.sumOf { it.height + 16 }, BufferedImage.TYPE_INT_RGB)
            val canvas = image.createGraphics()
            try {
                canvas.font = sampleFont(view.sampleScale, false)
                var top = 8
                for (block in blocks) {
                    for (line in block.lines) {
                        assertTrue(line.width <= 288 && top + line.baseline < image.height)
                        canvas.drawString(line.text, 16, top + line.baseline)
                    }
                    top += block.height + 16
                }
            } finally {
                canvas.dispose()
            }
            assertEquals(large, view.captions)
            assertEquals(if (large) "N" else null, view.contentNote)
            blocks[1].height
        }
        assertTrue(heights.last() > heights.first())
    }
}
