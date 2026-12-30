package studio.ui.kit.color

import studio.ui.kit.color.ContrastCheck.Use

enum class Ink(val use: Use) {
    Text(Use.Body), Accent(Use.Body), Heading(Use.Large), Outline(Use.Boundary)
}

/** Final sRGB surface and the inks drawn directly on it. */
data class Palette(
    val surface: Int,
    val text: Int,
    val accent: Int,
    val heading: Int,
    val outline: Int,
    val glass: Boolean
) {
    operator fun get(ink: Ink): Int = when (ink) {
        Ink.Text -> text
        Ink.Accent -> accent
        Ink.Heading -> heading
        Ink.Outline -> outline
    }

    fun passes(raised: Boolean) = surface in 0..0xffffff && !(raised && glass) &&
        Ink.entries.all { ink ->
            this[ink] in 0..0xffffff && ContrastCheck.passes(this[ink], surface, ink.use, raised)
        }
}

fun readingPalette(dark: Boolean, raised: Boolean): Palette = when {
    raised && dark -> Palette(0, 0xffffff, 0x87dcff, 0xffeeaa, 0xbbbbbb, false)
    raised -> Palette(0xffffff, 0, 0x003472, 0x422669, 0x454545, false)
    dark -> Palette(0x18202b, 0xe6e9ef, 0x85bfff, 0xadaaed, 0x818d9a, true)
    else -> Palette(0xf7f9fc, 0x252934, 0x164f92, 0x604584, 0x737e88, true)
}

fun selectPalette(dark: Boolean, userRaised: Boolean, systemRaised: Boolean) =
    readingPalette(dark, userRaised || systemRaised)

/** Resolve token edits against each default first. Reject the whole set if any variant fails. */
data class TitlePalettes(
    val light: Palette = readingPalette(false, false),
    val dark: Palette = readingPalette(true, false),
    val highLight: Palette = readingPalette(false, true),
    val highDark: Palette = readingPalette(true, true)
) {
    val valid = light.passes(false) && dark.passes(false) && highLight.passes(true) && highDark.passes(true)

    fun resolve(night: Boolean, raised: Boolean) = when {
        !valid -> readingPalette(night, raised)
        raised -> if (night) highDark else highLight
        else -> if (night) dark else light
    }
}
