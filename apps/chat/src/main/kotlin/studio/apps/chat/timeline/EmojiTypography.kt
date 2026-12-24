package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import java.util.concurrent.Executor

/** Use the same decision for cached measurement and drawing. Labels always retain the host typography. */
internal class EmojiTypography(
    private val loader: Emoji,
) {
    fun measurement(
        key: TextKey,
        normal: TextStyle,
    ): TextStyle {
        if (key.role != TextRole.BODY) return normal
        val mode = loader.enlarged(key.text) ?: return normal
        return normal.copy(fontSize = mode.sizeSp.sp, lineHeight = mode.lineHeightSp.sp)
    }

    fun bubble(
        input: BubbleInput,
        style: BubbleStyle,
    ): BubbleStyle =
        if (style.background && loader.enlarged(input.body) != null) {
            style.copy(background = false)
        } else {
            style
        }
}

@Composable
internal fun rememberEmojiTypography(worker: (Runnable) -> Unit): EmojiTypography {
    val app = LocalContext.current.applicationContext
    return remember(app, worker) { EmojiTypography(emojiLoader(app, Executor(worker))) }
}
