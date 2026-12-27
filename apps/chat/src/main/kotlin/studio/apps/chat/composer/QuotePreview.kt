package studio.apps.chat.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.apps.chat.live.LocalSenderOrder
import studio.apps.chat.live.senderColor
import studio.apps.chat.media.mediaLines
import studio.apps.chat.media.mediaSender
import studio.apps.chat.rememberControlAction
import studio.apps.chat.timeline.QuotedLine
import studio.apps.chat.timeline.quoteBlock
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute

private const val FULL = 1f

internal val LocalCanQuote = staticCompositionLocalOf<() -> Boolean> { { false } }

internal val LocalQuote = staticCompositionLocalOf<(Item.Bubble) -> Unit> { {} }

private data class QuoteSelection(
    val row: Item.Bubble,
    val after: Int,
)

/** Swiping adds only a dismissible preview. The director keeps ownership of any pending send. */
@Composable
internal fun quoteTimeline(
    host: AppPluginHost,
    sender: LiveSending,
    frame: State<SessionState>,
    timeline: @Composable () -> Unit,
) {
    val playback = frame.value.playback
    var selected by remember(sender, playback) { mutableStateOf<QuoteSelection?>(null) }
    // Observe focus changes, and recheck the live owner before dispatch between frames.
    val allowed =
        remember(
            sender,
            frame,
        ) { derivedStateOf { frame.value.director.allowsControls(OpContext.InThread(sender.thread)) } }
    val canQuote = remember(sender, allowed) { { allowed.value && sender.visible() } }
    val quote: (Item.Bubble) -> Unit =
        remember(sender, playback) {
            { item ->
                if (sender.visible()) {
                    selected = QuoteSelection(item, sender.playback.session.state.value.view.revealed)
                }
            }
        }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(FULL)) {
            CompositionLocalProvider(LocalQuote provides quote, LocalCanQuote provides canQuote, content = timeline)
        }
        val preview = selected ?: return@Column
        val current = frame.value
        val sent = preview.answeredByPlayer(current, sender, host)
        LaunchedEffect(preview, sent) { if (sent && selected === preview) selected = null }
        if (sent) return@Column
        val row = preview.row
        val slot = LocalSenderOrder.current?.get(row.from)
        val line = sender.quoteLine(current, host, row, Studio.colors, slot) ?: return@Column
        val dismiss = {
            val active = selected === preview
            if (active) selected = null
            active
        }
        quoteStrip(line, host.lex.text(LexKeys.LIVE_QUOTE_DISMISS), dismiss) {
            if (dismiss()) sender.jumpIfVisible(host, row)
        }
    }
}

private fun QuoteSelection.answeredByPlayer(
    current: SessionState,
    sender: LiveSending,
    host: AppPluginHost,
): Boolean {
    val player =
        host.title.cast.contacts
            .first { it.kind == ContactKind.ME }
            .id
    val items = current.view.items(OpContext.InThread(sender.thread))
    for (index in items.indices.reversed()) {
        val item = items[index]
        if (item.seq <= after) break
        if (item is Item.Bubble && item.from == player) return true
    }
    return false
}

@Composable
private fun quoteStrip(
    line: QuotedLine,
    close: String,
    dismiss: () -> Boolean,
    jump: () -> Unit,
) {
    val style = studioComposerStyle()
    val surface = Studio.colors.bubbleIn
    val action = rememberControlAction(dismiss)
    Row(Modifier.fillMaxWidth().background(surface), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(FULL)) {
            quoteBlock(line, style.text, surface, jump = { jump() })
        }
        Box(
            Modifier
                .size(CHAT_TARGET_DP.dp)
                .semantics {
                    contentDescription = close
                    onClick(action = action)
                }.clickable(role = Role.Button) { if (!action()) return@clickable },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Close, null, Modifier.size(Studio.dimens.space16), style.text.color)
        }
    }
}

private fun LiveSending.quoteLine(
    frame: SessionState,
    host: AppPluginHost,
    row: Item.Bubble,
    colors: ColorTokens,
    slot: Int?,
): QuotedLine? {
    val cast = host.title.cast
    val lines = frame.mediaLines(thread, row, cast, host.lex) ?: return null
    val accent = colors.senderColor(row.from, cast.contacts.find { it.id == row.from }?.colourSeed, slot)
    val body = row.body
    if (body !is Body.Text) return lines.quote(thread, row, accent)?.model
    val name = cast.mediaSender(thread, row.from) ?: return null
    return QuotedLine(row.seq.toLong(), name, body.text, accent)
}

/** The source might have disappeared after composition, before the tap. */
private fun LiveSending.jumpIfVisible(
    host: AppPluginHost,
    row: Item.Bubble,
) {
    if (!visible()) return
    val frame = playback.session.state.value
    val cast = host.title.cast
    if (frame.mediaLines(thread, row, cast, host.lex) == null) return
    val destination = cast.threads.singleOrNull { it.id == thread } ?: return
    host.nav.push(AppRoute(destination.host, thread, row.seq.toLong()))
}
