package studio.apps.chat.composer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import studio.apps.chat.live.LocalSenderOrder
import studio.apps.chat.live.senderColor
import studio.apps.chat.media.mediaLines
import studio.apps.chat.media.mediaSender
import studio.apps.chat.timeline.QuotedLine
import studio.apps.chat.timeline.quoteBlock
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.ui.kit.Studio
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute

private const val FULL = 1f

internal val LocalQuote = staticCompositionLocalOf<(Item.Bubble) -> Unit> { {} }

/** Swiping adds only a dismissible preview. The director keeps ownership of any pending send. */
@Composable
internal fun quoteTimeline(
    host: AppPluginHost,
    sender: LiveSending,
    frame: State<SessionState>,
    timeline: @Composable () -> Unit,
) {
    var selected by remember(sender) { mutableStateOf<Item.Bubble?>(null) }
    val quote: (Item.Bubble) -> Unit =
        remember(sender) {
            { item -> if (sender.visible()) selected = item }
        }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(FULL)) {
            CompositionLocalProvider(LocalQuote provides quote, content = timeline)
        }
        val row = selected ?: return@Column
        val slot = LocalSenderOrder.current?.get(row.from)
        val line = sender.quoteLine(frame.value, host, row, Studio.colors, slot) ?: return@Column
        val style = studioComposerStyle()
        quoteBlock(
            line,
            style.text,
            Studio.colors.bubbleIn,
            jump = {
                if (selected === row) {
                    selected = null
                    sender.jumpIfVisible(host, row)
                }
            },
        )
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
