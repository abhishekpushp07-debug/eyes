package studio.ui.hub

import java.awt.Color
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.font.TextLayout
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import studio.platform.a11y.ComfortSnapshot
import studio.platform.settings.TextScale
import studio.ui.hub.settings.*
import studio.ui.kit.jvmType
import studio.ui.kit.sampleFont

fun main() {
    val type = jvmType()
    val context = FontRenderContext(null, true, true)
    val reference = mutableMapOf<Section?, IntArray>()
    var count = 0
    for ((scale, saved) in listOf(1f to 1f, 2f to 1f, 1f to 2f)) {
        fixture(Opener.Hub, saved) { home, phone, store, applied, _ ->
            phone.value = ComfortSnapshot(fontScale = scale, boldText = true)
            check(store.get(TextScale) == saved && store.changes.value == 0L)
            for (page in listOf(null, Section.Reading, Section.Time)) {
                if (page != null) home.view.value.rows.single { it.label == page.label }.activate()
                val screen = home.view.value
                check(screen.section == page && screen.rows.isNotEmpty())
                val sample = screen.session
                check(sample == applied.last() && sample.fontScale == scale * saved && sample.bold)
                if (page == Section.Reading) {
                    val size = screen.rows.first()
                    check(size.sample == sample && size.value == "${(saved * 100).toInt()}%")
                    check(size.spoken == "Text size. Text grows up to twice its usual size. ${size.value}")
                }
                val blocks = screen.rows.map { row ->
                    check(row.spoken.contains(row.effect) && row.spoken.contains(row.value))
                    val text = listOfNotNull(row.label, row.effect, row.value, row.source,
                        row.sample?.let { "Aa 123" }).joinToString("\n")
                    type.text(text, 272, sample.fontScale, sample.bold)
                }
                val height = blocks.sumOf { it.height + 24 }
                val image = BufferedImage(320, height, BufferedImage.TYPE_INT_ARGB)
                val canvas = image.createGraphics()
                try {
                    val font = sampleFont(sample.fontScale, sample.bold)
                    canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                    canvas.color = Color.BLACK
                    var top = 0
                    for (block in blocks) {
                        check(block.width >= 48 && block.height + 24 >= 48)
                        for (line in block.lines) {
                            check(line.x >= 0 && line.x + line.width <= block.width)
                            check(line.baseline >= line.ascent && line.baseline + line.descent <= block.height)
                            if (line.text.isBlank()) continue
                            val layout = TextLayout(line.text, font, context)
                            val x = 24 + line.x
                            val y = top + 12 + line.baseline
                            val at = AffineTransform.getTranslateInstance(x.toDouble(), y.toDouble())
                            at.scale(line.drawScale.toDouble(), line.drawScale.toDouble())
                            at.translate(-minOf(0.0, layout.bounds.minX), 0.0)
                            val ink = layout.getOutline(at)
                            val bounds = ink.bounds
                            check(bounds.x >= x && bounds.x + bounds.width <= x + line.width)
                            check(bounds.y >= y - line.ascent && bounds.y + bounds.height <= y + line.descent)
                            canvas.fill(ink)
                            check((bounds.y until bounds.y + bounds.height).any { row ->
                                (bounds.x until bounds.x + bounds.width).any { col -> image.getRGB(col, row) != 0 }
                            })
                        }
                        top += block.height + 24
                    }
                    check(top == image.height)
                    // A phone at 2× and a saved 2× choice must draw the same unchanged controls.
                    if (sample.fontScale == 2f) {
                        val start = if (page == Section.Reading) blocks.first().height + 24 else 0
                        val pixels = image.getRGB(0, start, 320, height - start, null, 0, 320)
                        if (scale == 2f) reference[page] = pixels
                        else check(pixels.contentEquals(reference.getValue(page))) { "Saved scale drew differently" }
                    }
                    count++
                } finally {
                    canvas.dispose()
                }
                if (page != null) home.back()
            }
        }
    }
    check(count == 9 && reference.size == 3)
    println("P41.04 synthetic | 9 JVM renders, home / reading / time at 1x, phone 2x and saved 2x")
}
