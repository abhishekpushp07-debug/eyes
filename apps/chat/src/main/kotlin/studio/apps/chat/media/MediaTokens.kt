package studio.apps.chat.media

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.kernel.Lexicon
import studio.script.model.Lexicons
import studio.ui.kit.Studio
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.Dimens
import studio.ui.kit.tokens.Shapes

/** The graph may supply the skin palette at the conversation boundary. */
internal data class MediaPalette(
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val paper: Color,
)

internal object MediaTokens {
    val small = Dimens.space4
    val gap = Dimens.space8
    val inset = Dimens.space12
    val icon = Dimens.space24
    val touch = Dimens.minTouchTarget
    val rounded = Shapes.card
    val badge = RoundedCornerShape(6.dp)
    val body: TextStyle @Composable get() = Studio.type.body
    val detail: TextStyle @Composable get() = Studio.type.bodySmall
    val label: TextStyle @Composable get() = Studio.type.meta.copy(fontWeight = FontWeight.SemiBold)
    val title: TextStyle @Composable get() = Studio.type.header
    val light = ColorTokens.Light.mediaPalette()
    val dark = ColorTokens.Dark.mediaPalette()
}

private fun ColorTokens.mediaPalette() = MediaPalette(surface1, onSurfaceHigh, onSurfaceMedium, accent, paper)

internal val LocalMediaWords = staticCompositionLocalOf<Lexicon> { Lexicons.defaults }

internal val LocalMediaPalette = staticCompositionLocalOf { MediaTokens.light }

@Composable
internal fun mediaTheme(
    colors: MediaPalette = Studio.colors.mediaPalette(),
    words: Lexicon = LocalMediaWords.current,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalMediaPalette provides colors, LocalMediaWords provides words, content = content)
}

@Composable
internal fun mediaText(
    value: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MediaTokens.body,
    color: Color = LocalMediaPalette.current.ink,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(value, modifier, style.copy(color = color), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}
