package studio.surfaces.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import studio.ui.kit.Studio
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.TypeTokens

/** One ink for what holds, a second for the other place. The form says the same without any colour. */
@Immutable
internal data class NightInks(
    val ground: Color,
    val ink: Color,
    val second: Color,
    val bare: Color,
    val mark: Color,
)

/** The words of the night: what a thing says, its time, and the number in a bracket. */
@Immutable
internal data class NightLetters(
    val words: TextStyle,
    val time: TextStyle,
    val day: TextStyle,
    val number: TextStyle,
)

@Immutable
internal data class NightStyle(
    val inks: NightInks,
    val letters: NightLetters,
    val quiet: Color,
    val plain: Color,
    val loud: Color,
)

@Composable
internal fun nightStyle(): NightStyle {
    val colors = Studio.colors
    val type = Studio.type
    return remember(colors, type) {
        NightStyle(
            colors.inks(),
            type.letters(),
            colors.onSurfaceLow,
            colors.onSurfaceMedium,
            colors.onSurfaceHigh,
        )
    }
}

private fun ColorTokens.inks() = NightInks(surface0, onSurfaceHigh, pin, outline, accent)

private fun TypeTokens.letters() = NightLetters(bodySmall, meta, meta.copy(fontWeight = FontWeight.SemiBold), header)
