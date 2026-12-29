package studio.surfaces

import java.awt.image.BufferedImage
import studio.surfaces.guide.*
import studio.surfaces.tool.ToolFallback

/** Headless text and action bounds only. Android goldens remain separate. */
fun main() {
    val ladder = HintLadder(1, 2, emptyList(), group, true, ToolFallback.Always)
    fun shot(first: Boolean): BufferedImage {
        val sheet = checkNotNull(ladder.view())
        val action = (sheet.action as? HintAction.Options)?.label
        if (first) check(sheet.line != null && sheet.next != null && sheet.action == null)
        else check(sheet.line == null && action != null && sheet.next == null)
        val rows = listOfNotNull(sheet.title, sheet.line, action, sheet.remaining, sheet.next)
        val image = BufferedImage(320, 240, BufferedImage.TYPE_INT_ARGB)
        val canvas = image.createGraphics()
        try {
            val font = canvas.fontMetrics
            for ((i, row) in rows.withIndex()) {
                val y = 12 + i * (font.height + 12)
                check(font.stringWidth(row) in 1..(image.width - 24) && y + font.height <= image.height - 12)
                canvas.drawString(row, 12, y + font.ascent)
                check((y until y + font.height).any { j ->
                    (12 until image.width - 12).any { x -> image.getRGB(x, j) != 0 }
                })
            }
        } finally {
            canvas.dispose()
        }
        return image
    }
    checkNotNull(ladder.view()?.request).invoke()
    val first = shot(true)
    repeat(2) { checkNotNull(ladder.view()?.request).invoke() }
    val last = shot(false)
    check((0 until first.height).any { y ->
        (0 until first.width).any { x -> first.getRGB(x, y) != last.getRGB(x, y) }
    })
    println("P40.10 PASS 2 synthetic first/last rasters at 320x240. Android SHOT pending.")
}
