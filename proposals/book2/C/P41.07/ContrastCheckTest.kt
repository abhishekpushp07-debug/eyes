package studio.ui.kit

import java.awt.Color
import java.awt.image.BufferedImage
import studio.script.compiler.check.tokenContrast
import studio.ui.kit.color.*

// Headless JVM swatches. Sample interior pixels, never anti-aliased edges.
private fun render(palette: Palette, raised: Boolean) {
    val frame = BufferedImage(12, Ink.entries.size * 8, BufferedImage.TYPE_INT_RGB)
    val g = frame.createGraphics()
    try {
        g.color = Color(palette.surface)
        g.fillRect(0, 0, frame.width, frame.height)
        for (ink in Ink.entries) {
            g.color = Color(palette[ink])
            g.fillRect(2, 8 * ink.ordinal + 2, 6, 4)
        }
    } finally {
        g.dispose()
    }
    for (ink in Ink.entries) {
        val y = 8 * ink.ordinal + 3
        val fg = frame.getRGB(4, y) and 0xffffff
        val bg = frame.getRGB(10, y) and 0xffffff
        check(fg == palette[ink] && bg == palette.surface)
        check(ContrastCheck.passes(fg, bg, ink.use, raised)) { "Failed $ink on $palette" }
    }
}

fun main() {
    val defaults = TitlePalettes()
    val title = defaults.copy(
        light = defaults.light.copy(accent = 0x002255),
        dark = defaults.dark.copy(accent = 0xffddaa),
        highLight = defaults.highLight.copy(accent = 0x223300),
        highDark = defaults.highDark.copy(accent = 0xccff88)
    )
    check(tokenContrast(title) == null)
    val rejected = listOf(
        title.copy(light = title.light.copy(accent = title.light.surface)),
        title.copy(dark = title.dark.copy(surface = title.dark.text)),
        title.copy(highLight = title.highLight.copy(outline = 0x767676)),
        title.copy(highDark = title.highDark.copy(glass = true))
    )
    for (invalid in rejected) check(tokenContrast(invalid) == "TITLE_TOKEN_CONTRAST")
    for (dark in listOf(false, true)) {
        for (raised in listOf(false, true)) {
            val palette = readingPalette(dark, raised)
            for (invalid in rejected) check(invalid.resolve(dark, raised) == palette)
            val selected = title.resolve(dark, raised)
            check(selected != palette)
            render(selected, raised)
            check(tokenContrast(palette, raised) == null)
            check(raised != palette.glass)
            render(palette, raised)
            for (invalid in listOf(
                palette.copy(accent = palette.surface),
                palette.copy(surface = palette.text),
                palette.copy(outline = -1)
            )) check(tokenContrast(invalid, raised) == "TITLE_TOKEN_CONTRAST")
        }
        check(selectPalette(dark, false, false) == readingPalette(dark, false))
        for ((user, system) in listOf(false to true, true to false, true to true)) {
            check(selectPalette(dark, user, system) == readingPalette(dark, true))
        }
        check(tokenContrast(readingPalette(dark, true).copy(glass = true), true) == "TITLE_TOKEN_CONTRAST")
    }
    val white = 0xffffff
    for ((use, pass, fail) in listOf(
        Triple(ContrastCheck.Use.Body, 0x767676, 0x777777),
        Triple(ContrastCheck.Use.Large, 0x949494, 0x959595),
        Triple(ContrastCheck.Use.Boundary, 0x949494, 0x959595)
    )) {
        check(ContrastCheck.passes(pass, white, use))
        check(!ContrastCheck.passes(fail, white, use))
        check(ContrastCheck.passes(0x595959, white, use, true))
        check(!ContrastCheck.passes(0x5a5a5a, white, use, true))
    }
    println("4 palettes, 16 rendered pairs, 8 selections, 14 rejections, 12 threshold checks passed")
    println("Title colours OK | 16 more rendered pairs, 4 rejected sets, 16 safe fallbacks")
}
