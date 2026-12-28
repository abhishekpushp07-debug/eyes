package studio.script.compiler.check

import studio.ui.kit.color.ContrastCheck
import studio.ui.kit.color.Ink
import studio.ui.kit.color.Palette

/** Validate resolved overrides, including the unchanged inks on a changed surface. */
fun tokenContrast(colors: Palette, raised: Boolean): String? {
    if (colors.surface !in 0..0xffffff || (raised && colors.glass) ||
        Ink.entries.any { ink ->
            colors[ink] !in 0..0xffffff ||
                !ContrastCheck.passes(colors[ink], colors.surface, ink.use, raised)
        }
    ) return "TITLE_TOKEN_CONTRAST"
    return null
}
