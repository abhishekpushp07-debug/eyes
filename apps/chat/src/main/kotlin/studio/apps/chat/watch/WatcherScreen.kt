package studio.apps.chat.watch

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import studio.apps.chat.ChatStrings
import studio.apps.chat.earlierText
import studio.apps.chat.media.liveAttachment
import studio.apps.chat.media.mediaTheme
import studio.apps.chat.media.rememberChatMedia
import studio.apps.chat.timeline.ConversationSelection
import studio.apps.chat.timeline.MessageGraphics
import studio.apps.chat.timeline.MessageRow
import studio.apps.chat.timeline.PillRegistry
import studio.apps.chat.timeline.RowAlignment
import studio.apps.chat.timeline.conversationViewport
import studio.apps.chat.timeline.endsCall
import studio.apps.chat.timeline.eventRow
import studio.apps.chat.timeline.forwardedMessage
import studio.apps.chat.timeline.gap
import studio.apps.chat.timeline.rememberMessageGraphics
import studio.apps.chat.timeline.stream
import studio.apps.chat.timeline.timelineRows
import studio.apps.chat.timeline.typedAt
import studio.apps.chat.timeline.unknownStrip
import studio.apps.chat.titledPage
import studio.engine.world.Item
import studio.kernel.StoryDate
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.words.P53Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pill
import studio.ui.phone.plugin.AppPluginHost

private const val UNREAD_ALPHA = 0.38f
private const val LINE_DP = 2
private const val LINE_GAP_DP = 8
private const val START = 0f
private const val VOICE_DP = 1
private const val STRONG_LETTERS = "high_text_contrast_enabled"
private const val OFF = 0

/** The same rows in the same places. Nothing on this page counts, explains or answers. */
@Composable
internal fun watcherScreen(
    host: AppPluginHost,
    page: WatchedPage,
    close: () -> Unit,
) {
    val cast = host.title.cast
    val thread = cast.threads.firstOrNull { it.id == page.thread } ?: return
    val player = cast.contacts.singleOrNull { it.kind == ContactKind.ME } ?: return
    val context = LocalContext.current
    val contrast = remember(context, page) { context.wantsStrongLetters() }
    titledPage(page.line, host.lex.text(LexKeys.CHAT_BACK), close) {
        conversationViewport { width, area ->
            val selection = remember(page) { ConversationSelection {} }
            val graphics = rememberMessageGraphics(host, thread, width, player.id, selection)
            val rows = remember(host, page, graphics) { WatcherRows(host, page, graphics, selection, width) }
            val list = remember(page) { page.rows.stream(dots = false, narrating = false, earlierLabel = null) }
            CompositionLocalProvider(rememberChatMedia(host, thread.id, IntSize(width, width))) {
                mediaTheme(words = host.lex) {
                    timelineRows(list, rememberLazyListState(), area, RowAlignment(false)) { index ->
                        val row = page.row(index)
                        rows.row(row, sight(page.read(row.item), contrast))
                    }
                }
            }
        }
    }
}

/** The chat's own row shapes with the chat's own spaces between them. */
private class WatcherRows(
    private val host: AppPluginHost,
    page: WatchedPage,
    private val graphics: MessageGraphics,
    private val selection: ConversationSelection,
    private val width: Int,
) {
    private val words = ChatStrings(host.lex)
    private val events = PillRegistry.standard(host.lex)
    private val notRead = host.lex.text(P53Words.NOT_READ)
    private val today: StoryDate? = host.session.currentClock?.date
    private val thread = page.thread

    @Composable
    fun row(
        row: MessageRow,
        sight: Sight,
    ) {
        if (row.item.endsCall(row.previous, thread)) return
        val gap = row.gap(thread)
        val line = Modifier.sideLine(Studio.colors.onSurfaceHigh.takeIf { sight == Sight.LINED })
        Column(
            Modifier.fillMaxWidth().then(line).padding(bottom = gap),
            horizontalAlignment = if (row.outgoing(graphics.cast.player)) Alignment.End else Alignment.Start,
        ) {
            graphics.unknownStrip(host, row.index)
            row.date?.let {
                val marker = Modifier.align(Alignment.CenterHorizontally).padding(vertical = Studio.dimens.space8)
                Pill(words.dateLabel(it, today), modifier = marker)
            }
            Box(Modifier.dimmed(sight == Sight.DIMMED).semantics(mergeDescendants = true) {}) {
                draw(row)
                // It lies in the last corner of the row, so it is spoken after the words and the time.
                if (sight != Sight.READ) {
                    Spacer(
                        Modifier
                            .align(
                                Alignment.BottomEnd,
                            ).size(VOICE_DP.dp)
                            .semantics { contentDescription = notRead },
                    )
                }
            }
        }
    }

    @Composable
    private fun draw(row: MessageRow) {
        val item = row.item as? Item.Bubble ?: return eventRow(row.item, host, events, thread, row.next)
        graphics.groupRow(item, row.first, row.last) {
            if (item.meta.forwarded) {
                val label = host.lex.text(LexKeys.CHAT_FORWARDED)
                forwardedMessage(label, item.from == graphics.cast.player, Modifier) { bubble(row, item) }
            } else {
                bubble(row, item)
            }
        }
    }

    @Composable
    private fun bubble(
        row: MessageRow,
        item: Item.Bubble,
    ) {
        if (item.body is Body.Text) {
            val input = remember(row) { graphics.cast.input(item, row.first, row.previous.typedAt(), row.edit) }
            graphics.drawMessage(item, input, row.last, Modifier, selection)
            return
        }
        // A picture is looked at here and opened in the chat.
        val label = item.body.earlierText(host.lex)
        Box(Modifier.clearAndSetSemantics { contentDescription = label }) {
            liveAttachment(host, thread, item, width)
            Box(Modifier.matchParentSize().pointerInput(Unit) {})
        }
    }
}

/** The whole row fades as one layer. Its letters and colours stay the chat's. */
private fun Modifier.dimmed(yes: Boolean): Modifier = if (yes) graphicsLayer { alpha = UNREAD_ALPHA } else this

private fun Modifier.sideLine(color: Color?): Modifier =
    if (color == null) {
        this
    } else {
        drawBehind {
            val x = -LINE_GAP_DP.dp.toPx()
            drawLine(color, Offset(x, START), Offset(x, size.height), LINE_DP.dp.toPx())
        }
    }

/** The phone's own setting for people who need strong letters. A phone that will not say has it off. */
private fun Context.wantsStrongLetters(): Boolean =
    try {
        Settings.Secure.getInt(contentResolver, STRONG_LETTERS, OFF) != OFF
    } catch (_: SecurityException) {
        false
    }
