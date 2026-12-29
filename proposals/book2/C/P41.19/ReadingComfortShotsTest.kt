package studio.ui.hub

import java.awt.Color
import java.awt.Font
import java.awt.font.FontRenderContext
import java.awt.font.LineBreakMeasurer
import java.awt.font.TextAttribute
import java.text.AttributedString
import kotlin.math.ceil
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import studio.ui.hub.settings.ReadingComfort
import studio.ui.hub.settings.ReadingComfort.*
import studio.ui.hub.settings.SettingsSample
import studio.ui.kit.type.Line
import studio.ui.kit.type.ScaledType

private fun font(scale: Float, bold: Boolean) =
    Font(Font.SANS_SERIF, if (bold) Font.BOLD else Font.PLAIN, 16).deriveFont(16 * scale)

// Kit test helpers are absent from the hub classpath.
internal fun readingType() = ScaledType { text, width, scale, bold ->
    val source = AttributedString(text.ifEmpty { " " })
    source.addAttribute(TextAttribute.FONT, font(scale, bold))
    val breaks = LineBreakMeasurer(source.iterator, FontRenderContext(null, true, true))
    buildList {
        do {
            val start = breaks.position
            val layout = breaks.nextLayout(width.toFloat())
            val part = text.substring(start, minOf(text.length, breaks.position))
            add(Line(part, ceil(layout.visibleAdvance).toInt(), ceil(layout.ascent).toInt(),
                ceil(layout.descent + layout.leading).toInt()))
        } while (breaks.position < text.length)
    }
}

fun main() {
    val type = readingType()
    val comfort = ReadingComfort(Spacing.Widest, plain = true, alwaysTime = true, pace = Pace.Slow)
    val messages = listOf(
        Entry(1, "First sample message on a narrow screen.", 400, 125, "12:30"),
        Entry(2, "A short reply.", 200, 80, "12:31"),
    )
    var rendered = 0
    for (scale in listOf(1f, 1.5f, 2f)) for (bold in listOf(false, true)) {
        val sample = SettingsSample(scale, bold, false, false, false, false)
        val plans = messages.map { comfort.present(it, type, 244, sample) }
        check(plans.map { it.gapMs } == listOf(600L, 300L))
        val image = BufferedImage(320, 12 + plans.sumOf { it.block.height + 36 }, BufferedImage.TYPE_INT_RGB)
        val canvas = image.createGraphics()
        try {
            canvas.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
            canvas.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            canvas.color = Color(0xe3e9eb)
            canvas.fillRect(0, 0, image.width, image.height)
            var top = 12
            for ((index, plan) in plans.withIndex()) {
                val left = if (index == 0) 12 else 40
                val base = if (index == 0) Color.WHITE else Color(0xc7ebe0)
                val block = plan.block
                check(block.lines.last().text == messages[index].timestamp)
                check(plan.spoken == "${messages[index].text}\n${messages[index].timestamp}")
                plan.background({
                    canvas.color = base
                    canvas.fillRoundRect(left, top, block.width + 24, block.height + 24, 16, 16)
                }, { error("Plain messages must skip decoration") })
                canvas.color = Color(0x172a32)
                plan.forEachLine { line, offset ->
                    if (offset < 0) check(line.text == plan.entry.timestamp)
                    else check(plan.entry.text.startsWith(line.text, offset))
                    val y = top + 12 + line.baseline
                    check(line.width <= block.width && y + line.descent <= top + 12 + block.height)
                    canvas.font = font(scale * line.drawScale, bold)
                    canvas.drawString(line.text, left + 12 + line.x, y)
                    check((y - line.ascent until y + line.descent).any { row ->
                        (left + 12 until left + 12 + block.width).any { image.getRGB(it, row) != base.rgb }
                    })
                }
                top += block.height + 36
            }
            check(top == image.height)
            rendered++
        } finally {
            canvas.dispose()
        }
    }
    println("ReadingComfortShots OK • $rendered in-memory 320 px conversations, 2 messages, all controls enabled")
}
