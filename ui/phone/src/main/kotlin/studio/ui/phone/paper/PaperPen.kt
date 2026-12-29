package studio.ui.phone.paper

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import studio.ui.kit.tokens.ColorTokens

/** What the player marks on a page. Paper stays pale at night, so an accent made for a dark screen is mixed with ink. */
public val ColorTokens.pen: Color
    get() = if (accent.luminance() < PALE) accent else lerp(accent, onPaper, INK)

private const val PALE = 0.18f
private const val INK = 0.65f
