package studio.apps.chat.live

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.apps.chat.gesture.MessageTarget
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.script.model.LexKeys

private const val INSET = 16
private const val SPACE = 6

/** A date-only archive label carries no trustworthy time of day, even if encoded as midnight. */
internal val Item.Bubble.messageTime: StoryInstant? get() = at?.takeUnless { meta.dated }

internal data class FileInfo(
    val taken: StoryInstant?,
    val sent: StoryInstant?,
    val device: String?,
)

@Immutable
internal data class MessageInfo(
    val sender: String,
    val times: ReceiptTimes?,
    val outgoing: Boolean,
    val typed: StoryInstant? = null,
    val details: Details = Details(),
) {
    data class Details(
        val file: FileInfo? = null,
        val dateOnly: String? = null,
    )

    fun lines(words: Lexicon): List<String> =
        buildList {
            details.dateOnly?.let { add(it) }
            typed?.let { add(words.time(LexKeys.LIVE_INFO_TYPED, it)) }
            times?.let { add(words.time(LexKeys.LIVE_INFO_SENT, it.sent)) }
            if (outgoing && times != null) {
                times.delivered?.let { add(words.time(LexKeys.LIVE_INFO_DELIVERED, it)) }
                times.read?.let { add(words.time(LexKeys.LIVE_INFO_READ, it)) }
            }
            details.file?.let { addAll(it.lines(words, times?.sent)) }
        }
}

internal fun FileInfo.lines(
    words: Lexicon,
    messageTime: StoryInstant?,
): List<String> =
    buildList {
        taken?.let { add(words.time(LexKeys.LIVE_INFO_TAKEN, it)) }
        sent?.takeIf { it != messageTime }?.let { add(words.time(LexKeys.LIVE_INFO_FILE_SENT, it)) }
        device?.takeIf { it.isNotBlank() }?.let { add(words.text(LexKeys.LIVE_INFO_DEVICE, "device" to it)) }
    }

private fun Lexicon.time(
    key: String,
    at: StoryInstant,
): String = text(key, "date" to at.date.format(), "time" to at.clock.format())

@Composable
internal fun messageInfo(
    target: MessageTarget,
    info: MessageInfo,
    words: Lexicon,
    style: TextStyle,
    readFile: (MessageTarget) -> Unit,
) {
    val lines = remember(info, words) { info.lines(words) }
    if (info.details.file != null) LaunchedEffect(target) { readFile(target) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(INSET.dp)) {
        if (info.sender.isNotBlank()) BasicText(info.sender, Modifier.semantics { heading() }, style = style)
        for (line in lines) BasicText(line, Modifier.padding(top = SPACE.dp), style = style)
    }
}
