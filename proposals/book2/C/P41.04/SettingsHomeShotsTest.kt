package studio.ui.hub

import java.awt.Color
import java.awt.image.BufferedImage
import studio.platform.a11y.ComfortSnapshot
import studio.ui.hub.settings.*
import studio.ui.kit.jvmType
import studio.ui.kit.sampleFont

fun main() = fixture(Opener.Hub) { home, phone, _, _, _ ->
    val type = jvmType()
    var count = 0
    for (scale in listOf(1f, 2f)) {
        phone.value = ComfortSnapshot(fontScale = scale, boldText = true)
        for (page in listOf(null, Section.Reading, Section.Time)) {
            if (page != null) home.view.value.rows.single { it.label == page.label }.activate()
            val screen = home.view.value
            check(screen.section == page && screen.rows.isNotEmpty())
            val blocks = screen.rows.map { row ->
                check(row.spoken.contains(row.effect) && row.spoken.contains(row.value))
                val text = listOfNotNull(row.label, row.effect, row.value, row.source,
                    row.sample?.let { "Aa 123" }).joinToString("\n")
                type.text(text, 272, screen.session.fontScale, screen.session.bold)
            }
            val height = blocks.sumOf { it.height + 24 }
            val image = BufferedImage(320, height, BufferedImage.TYPE_INT_ARGB)
            val canvas = image.createGraphics()
            try {
                canvas.font = sampleFont(scale, screen.session.bold)
                canvas.color = Color.BLACK
                var top = 0
                for (block in blocks) {
                    check(block.width >= 48 && block.height + 24 >= 48)
                    for (line in block.lines) {
                        check(line.width <= block.width && line.baseline + line.descent <= block.height)
                        canvas.drawString(line.text, 24, top + 12 + line.baseline)
                    }
                    check((top until top + block.height + 24).any { y -> (0 until 320).any { x ->
                        image.getRGB(x, y) != 0
                    } })
                    top += block.height + 24
                }
                check(top == image.height)
                count++
            } finally {
                canvas.dispose()
            }
            if (page != null) home.back()
        }
    }
    println("P41.04 synthetic | $count in-memory JVM renders, home / reading / time at 1 and 2")
}
