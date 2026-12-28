package studio.ui.kit

import java.awt.Font
import java.awt.font.FontRenderContext
import java.awt.font.LineBreakMeasurer
import java.awt.font.TextAttribute
import java.awt.image.BufferedImage
import java.text.AttributedString
import kotlin.math.ceil
import studio.ui.kit.type.*

fun sampleFont(scale: Float, bold: Boolean) =
    Font(Font.SANS_SERIF, if (bold) Font.BOLD else Font.PLAIN, 16).deriveFont(16 * scale)

fun jvmType() = ScaledType { text, width, scale, bold ->
    val source = text.ifEmpty { " " }
    val run = AttributedString(source)
    run.addAttribute(TextAttribute.FONT, sampleFont(scale, bold))
    val breaks = LineBreakMeasurer(run.iterator, FontRenderContext(null, true, true))
    buildList {
        while (breaks.position < source.length) {
            val start = breaks.position
            val layout = breaks.nextLayout(width.toFloat())
            val part = if (text.isEmpty()) "" else text.substring(start, breaks.position)
            add(Line(part, ceil(layout.visibleAdvance).toInt(), ceil(layout.ascent).toInt(),
                ceil(layout.descent + layout.leading).toInt()))
        }
    }
}

fun main() {
    val type = jvmType()
    var count = 0
    for (scale in listOf(1f, 1.5f, 2f)) {
        val scenes = listOf(
            type.bubble("Sample preview text for a narrow display", 160, 272, scale),
            type.row("Next action", "Choose option", 272, scale),
            type.text("Pinned sample\nABCDEFGHIJKL", 192, scale, true)
        )
        for ((index, block) in scenes.withIndex()) {
            val image = BufferedImage(block.width + 16, block.height + 16, BufferedImage.TYPE_INT_ARGB)
            val canvas = image.createGraphics()
            try {
                canvas.font = sampleFont(scale, index == 2)
                for (line in block.lines) {
                    check(line.x >= 0 && line.x + line.width <= block.width)
                    check(line.baseline >= line.ascent && line.baseline + line.descent <= block.height)
                    canvas.drawString(line.text, line.x + 8, line.baseline + 8)
                }
                check((8 until image.height - 8).any { y ->
                    (8 until image.width - 8).any { x -> image.getRGB(x, y) != 0 }
                })
                count++
            } finally {
                canvas.dispose()
            }
        }
    }
    println("P41.05 synthetic | $count in-memory JVM renders, bubble / decision / pin at 1, 1.5, 2")
}
