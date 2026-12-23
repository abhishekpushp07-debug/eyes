package studio.apps.chat.live

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.apps.chat.composer.CHAT_TARGET_DP
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.thread.HeaderState
import studio.kernel.ThreadId
import studio.script.model.ThreadKind

private const val PADDING = 12
private const val MAX_VISIBLE = 4
private const val MASK = "••••"

internal data class UnknownLabels(
    val notice: String,
    val block: String,
    val add: String,
)

/** Takes no contact name, photo, presence or typing source. A subsequent story reveal replaces this header. */
internal fun unknownHeader(
    thread: ThreadId,
    masked: String,
): HeaderState {
    val safe =
        masked.any { it == '•' || it == '*' } &&
            masked.count(Char::isDigit) <= MAX_VISIBLE && masked.none(Char::isLetter)
    val title = if (safe) masked else MASK
    return HeaderState(ThreadLabel(thread, ThreadKind.UNKNOWN_NUMBER, title))
}

/** Put in the oldest lazy item so it leaves with the history. */
@Composable
internal fun unknownStrip(
    words: UnknownLabels,
    style: TextStyle,
) {
    Column(Modifier.fillMaxWidth().padding(PADDING.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(words.notice, style = style)
        Row {
            for (label in listOf(words.block, words.add)) {
                BasicText(
                    label,
                    Modifier.heightIn(min = CHAT_TARGET_DP.dp).padding(PADDING.dp).semantics {
                        role = Role.Button
                        disabled()
                    },
                    style = style,
                )
            }
        }
    }
}
