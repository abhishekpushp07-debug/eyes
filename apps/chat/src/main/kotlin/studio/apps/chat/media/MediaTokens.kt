package studio.apps.chat.media

import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.unit.sp
import studio.kernel.Lexicon
import studio.script.model.Lexicons

/** The graph may supply the skin palette at the conversation boundary. */
internal data class MediaPalette(
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val paper: Color,
)

internal object MediaTokens {
    val small = 4.dp
    val gap = 8.dp
    val inset = 12.dp
    val icon = 24.dp
    val touch = 48.dp
    val rounded = RoundedCornerShape(14.dp)
    val badge = RoundedCornerShape(6.dp)
    val body = TextStyle(fontSize = 15.sp, lineHeight = 21.sp)
    val detail = TextStyle(fontSize = 13.sp, lineHeight = 17.sp)
    val label = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold)
    val title = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val light =
        MediaPalette(
            Color(0xffeff3f6),
            Color(0xff142333),
            Color(0xff4b6270),
            Color(0xff00665f),
            Color(0xfffffaf0),
        )
    val dark =
        MediaPalette(
            Color(0xff253440),
            Color(0xfff5f8fa),
            Color(0xffb9c9d2),
            Color(0xff77ded0),
            Color(0xfffffaf0),
        )
}

internal val LocalMediaWords = staticCompositionLocalOf<Lexicon> { Lexicons.defaults }

internal val LocalMediaPalette = staticCompositionLocalOf { MediaTokens.light }

@Composable
internal fun mediaTheme(
    colors: MediaPalette = if (isSystemInDarkTheme()) MediaTokens.dark else MediaTokens.light,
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
