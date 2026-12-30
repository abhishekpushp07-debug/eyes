package studio.ui.settings.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.panel.PanelReply
import studio.panel.ReplyAbout
import studio.script.model.words.P57AfterWords
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text

/** What a new build answers him, one card after the other. Whoever is called away in the middle of one finds it again. */
@Stable
public class ReplyState(
    /** Only the replies to what he himself said or wrote: his phone picks them, and nobody else knows. */
    replies: List<PanelReply>,
    private val read: (PanelReply) -> Unit,
) {
    private var waiting by mutableStateOf(replies)
    public val reply: PanelReply? get() = waiting.firstOrNull()

    /** Only now [card] counts as read. A second tap in the same moment finds it gone and leaves the next one alone. */
    public fun putAway(card: PanelReply) {
        if (card != reply) return
        read(card)
        waiting = waiting - card
    }
}

/** He was lost, somebody listened, and this is what came of it. */
@Composable
public fun Reply(
    state: ReplyState,
    modifier: Modifier = Modifier,
) {
    val reply = state.reply ?: return
    val words = Studio.lexicon
    val d = Studio.dimens
    val colors = Studio.colors
    val shape = Studio.shapes.card
    Column(
        modifier
            .widthIn(max = WIDEST.dp)
            .fillMaxWidth()
            .border(d.outline, colors.outline, shape)
            .background(colors.surface2, shape)
            .padding(start = d.space16, top = d.space16, end = d.space8, bottom = d.space4),
    ) {
        // A long answer scrolls, so that the way out of it is always there.
        val read = Modifier.weight(FILL, fill = false).verticalScroll(key(reply) { rememberScrollState() })
        Column(read.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(d.space8)) {
            val place = words.text(P57AfterWords.REPLY_HEAD, "day" to "${reply.at.episode}", "clock" to reply.clock)
            Text(place, Modifier.heading(), Studio.type.label, colors.accent)
            replyLead(reply)?.let { Text(words.text(it), style = Studio.type.header) }
            Text(reply.text)
        }
        QuietButton(words.text(P57AfterWords.REPLY_READ), { state.putAway(reply) }, Modifier.align(Alignment.End))
    }
}

/** Our own line stands only over a place that was unclear and is different now. The sentence below it says the rest. */
internal fun replyLead(reply: PanelReply): String? =
    P57AfterWords.REPLY_CHANGED.takeIf {
        reply.about == ReplyAbout.CHANGED && reply.broke == null && reply.wrote == null
    }

private const val FILL = 1f
