package studio.surfaces

import java.awt.image.BufferedImage
import studio.surfaces.guide.*

fun main() {
    val controls = mapOf(
        "Proof" to CoachBounds(4, 144, 52, 192),
        "Search" to CoachBounds(260, 4, 308, 52),
        "Mark words" to CoachBounds(200, 0, 280, 480)
    )
    for ((label, control) in controls) {
        val layer = BufferedImage(320, 480, BufferedImage.TYPE_INT_ARGB)
        val canvas = layer.createGraphics()
        try {
            val metrics = canvas.fontMetrics
            val width = metrics.stringWidth(label) + 16
            val height = metrics.height + 8
            val mark = checkNotNull(coachMark(label, control, width, height, layer.width, layer.height, 8))
            val box = mark.bounds
            check(box.right <= layer.width && box.bottom <= layer.height)
            check(box.right + 8 <= control.left || box.left >= control.right + 8 ||
                box.bottom + 8 <= control.top || box.top >= control.bottom + 8)
            canvas.drawString(mark.line, box.left + 8, box.top + 4 + metrics.ascent)
            check((box.top until box.bottom).any { y ->
                (box.left until box.right).any { x -> layer.getRGB(x, y) != 0 }
            })
        } finally {
            canvas.dispose()
        }
    }
    val full = CoachBounds(0, 0, 320, 480)
    check(coachMark("Sample", full, 72, 24, 320, 480, 8) == null)
    check(coachMark("Two\nlines", controls.getValue("Proof"), 72, 24, 320, 480, 8) == null)
    println("P40.05 3 synthetic JVM overlays, 2 placement rejections. Android SHOT pending.")
}
