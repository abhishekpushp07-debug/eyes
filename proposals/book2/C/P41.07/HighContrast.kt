package studio.ui.kit.color

import studio.ui.kit.color.ContrastCheck.Use

enum class Ink(val use: Use) {
    Text(Use.Body), Accent(Use.Body), Heading(Use.Large), Outline(Use.Boundary), OnError(Use.Body)
}

/** Final opaque sRGB samples. Error text uses the solid error fill even when the page has glass. */
data class Palette(
    val surface: Int,
    val text: Int,
    val accent: Int,
    val heading: Int,
    val outline: Int,
    val glass: Boolean,
    val errorSurface: Int = surface,
    val onError: Int = text
) {
    operator fun get(ink: Ink): Int = when (ink) {
        Ink.Text -> text
        Ink.Accent -> accent
        Ink.Heading -> heading
        Ink.Outline -> outline
        Ink.OnError -> onError
    }

    fun background(ink: Ink) = if (ink == Ink.OnError) errorSurface else surface

    fun passes(raised: Boolean) = !(raised && glass) &&
        Ink.entries.all { ink ->
            val bg = background(ink)
            bg in 0..0xffffff && this[ink] in 0..0xffffff && ContrastCheck.passes(this[ink], bg, ink.use, raised)
        }
}

fun readingPalette(dark: Boolean, raised: Boolean): Palette = when {
    raised && dark -> Palette(0, 0xffffff, 0x87dcff, 0xffeeaa, 0xbbbbbb, false, 0xffdad6, 0)
    raised -> Palette(0xffffff, 0, 0x003472, 0x422669, 0x454545, false, 0x531318, 0xffffff)
    dark -> Palette(0x18202b, 0xe6e9ef, 0x85bfff, 0xadaaed, 0x818d9a, true, 0xffdad6, 0x410009)
    else -> Palette(0xf7f9fc, 0x252934, 0x164f92, 0x604584, 0x737e88, true, 0x531318, 0xffdad6)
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
