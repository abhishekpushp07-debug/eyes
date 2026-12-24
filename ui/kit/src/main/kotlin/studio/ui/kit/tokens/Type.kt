@file:Suppress("ktlint:standard:filename")

package studio.ui.kit.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Keep system font fallback, including Compose UI text's EmojiCompat support. */
@Immutable
public class TypeTokens private constructor(
    private val scale: Float,
) {
    public val title: TextStyle = style(TITLE, TITLE_LINE, weight = FontWeight.SemiBold)
    public val header: TextStyle = style(HEADER, HEADER_LINE, weight = FontWeight.SemiBold)
    public val body: TextStyle = style(BODY, BODY_LINE)
    public val bodySmall: TextStyle = style(SMALL, SMALL_LINE)
    public val meta: TextStyle = style(META, META_LINE)
    public val label: TextStyle = style(SMALL, SMALL_LINE, weight = FontWeight.Medium)
    public val mono: TextStyle = style(SMALL, MONO_LINE, FontFamily.Monospace)
    public val narration: TextStyle = style(NARRATION, NARRATION_LINE, FontFamily.Serif)

    private fun style(
        size: Int,
        height: Int,
        family: FontFamily = FontFamily.SansSerif,
        weight: FontWeight = FontWeight.Normal,
    ): TextStyle =
        TextStyle(
            fontFamily = family,
            fontWeight = weight,
            fontSize = (size * scale).sp,
            lineHeight = (height * scale).sp,
        )

    public companion object {
        public val Default: TypeTokens = TypeTokens(STANDARD)

        public fun atScale(scale: Float): TypeTokens {
            require(scale.isFinite() && scale > ZERO)
            return if (scale == STANDARD) Default else TypeTokens(scale)
        }
    }
}

private const val STANDARD = 1f
private const val ZERO = 0f
private const val TITLE = 26
private const val TITLE_LINE = 34
private const val HEADER = 19
private const val HEADER_LINE = 26
private const val BODY = 16
private const val BODY_LINE = 24
private const val SMALL = 14
private const val SMALL_LINE = 20
private const val META = 11
private const val META_LINE = 16
private const val MONO_LINE = 21
private const val NARRATION = 18
private const val NARRATION_LINE = 28
