package studio.ui.kit

import java.awt.Font
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.font.LineBreakMeasurer
import java.awt.font.TextAttribute
import java.awt.font.TextLayout
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.text.AttributedString
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.ceil
import studio.ui.kit.type.*

fun sampleFont(scale: Float, bold: Boolean) =
    Font(Font.SANS_SERIF, if (bold) Font.BOLD else Font.PLAIN, 16).deriveFont(16 * scale)

private val context = FontRenderContext(null, true, true)

fun jvmType() = ScaledType { text, width, scale, bold ->
    val source = text.ifEmpty { " " }
    val font = sampleFont(scale, bold)
    val run = AttributedString(source)
    run.addAttribute(TextAttribute.FONT, font)
    val breaks = LineBreakMeasurer(run.iterator, context)
    val clusters = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(source) }
    buildList {
        while (breaks.position < source.length) {
            val start = breaks.position
            val first = clusters.following(start)
            val candidate = breaks.nextOffset(width.toFloat())
            var end = maxOf(first, if (clusters.isBoundary(candidate)) candidate else clusters.preceding(candidate))
            while (true) {
                val part = source.substring(start, end)
                val layout = TextLayout(part, font, context)
                val ink = layout.bounds
                val span = ceil(maxOf(layout.visibleAdvance.toDouble(), ink.maxX) - minOf(0.0, ink.minX)).toInt()
                if (span <= width || end == first) {
                    add(Line(if (text.isEmpty()) "" else part, span,
                        ceil(maxOf(layout.ascent.toDouble(), -ink.minY)).toInt(),
                        ceil(maxOf((layout.descent + layout.leading).toDouble(), ink.maxY)).toInt()))
                    breaks.position = end
                    break
                }
                end = clusters.preceding(end)
            }
        }
    }
}

private fun render(block: Block, scale: Float, bold: Boolean) {
    val image = BufferedImage(block.width + 16, block.height + 16, BufferedImage.TYPE_INT_ARGB)
    val canvas = image.createGraphics()
    try {
        canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        for (line in block.lines) {
            check(line.x >= 0 && line.x + line.width <= block.width)
            check(line.baseline >= line.ascent && line.baseline + line.descent <= block.height)
            if (line.text.isBlank()) continue
            val layout = TextLayout(line.text, sampleFont(scale, bold), context)
            val at = AffineTransform.getTranslateInstance(line.x + 8.0, line.baseline + 8.0)
            at.scale(line.drawScale.toDouble(), line.drawScale.toDouble())
            at.translate(-minOf(0.0, layout.bounds.minX), 0.0)
            canvas.fill(layout.getOutline(at))
            check((8 + line.baseline - line.ascent until 8 + line.baseline + line.descent).any { y ->
                (8 + line.x until 8 + line.x + line.width).any { x -> image.getRGB(x, y) != 0 }
            })
        }
        for (y in 0 until image.height) for (x in 0 until image.width) {
            if (x - 8 !in 0 until block.width || y - 8 !in 0 until block.height) check(image.getRGB(x, y) == 0)
        }
    } finally {
        canvas.dispose()
    }
}

fun main() {
    val type = jvmType()
    var count = 0
    for (scale in listOf(1f, 1.5f, 2f)) {
        render(type.bubble("Sample preview text for a narrow display", 160, 272, scale), scale, false)
        render(type.row("Next action", "Choose option", 272, scale), scale, false)
        render(type.text("Pinned sample\nABCDEFGHIJKL", 192, scale, true), scale, true)
        render(type.text("WjABCDEFGHIJKL", 16, scale, true), scale, true)
        count += 4
    }
    println("P41.05 synthetic | $count JVM renders with ink bounds, bubble / decision / pin / narrow at 1, 1.5, 2")
}
