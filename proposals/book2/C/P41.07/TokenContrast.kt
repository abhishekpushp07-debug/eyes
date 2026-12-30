package studio.script.compiler.check

import studio.ui.kit.color.Palette
import studio.ui.kit.color.TitlePalettes

/** Validate resolved overrides, including the unchanged inks on a changed surface. */
fun tokenContrast(colors: Palette, raised: Boolean): String? =
    if (colors.passes(raised)) null else "TITLE_TOKEN_CONTRAST"

fun tokenContrast(colors: TitlePalettes): String? = if (colors.valid) null else "TITLE_TOKEN_CONTRAST"
