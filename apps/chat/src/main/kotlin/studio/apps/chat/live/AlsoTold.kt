package studio.apps.chat.live

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.apps.chat.chatPlayback
import studio.apps.chat.composer.CHAT_TARGET_DP
import studio.apps.chat.composer.nameOf
import studio.apps.chat.gesture.MessageTarget
import studio.engine.query.Ledgers
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ir.OpContext
import studio.script.model.words.P61Words
import studio.ui.kit.Studio
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute

private const val INSET = 16

/** Another message of his about the same thing: with whom, and at which minute. */
@Immutable
internal data class AlsoTold(
    val on: ThreadId,
    val seq: Int,
    val line: String,
)

/** Only what he has sent, in the order in which he sent it. Who else read it stands nowhere. */
internal fun SessionState.alsoTold(
    message: MessageTarget,
    cast: Cast,
): List<AlsoTold> =
    Ledgers.others(this, message.seq.toInt()).map { other ->
        val row = view.items(OpContext.InThread(other.on)).find { it.seq == other.seq } as? Item.Bubble
        val minute = row?.messageTime?.clock?.format()
        AlsoTold(other.on, other.seq, listOfNotNull(cast.nameOf(other.on), minute).joinToString(" · "))
    }

/** So nobody has to keep in his head what he told to whom. A tap goes there, and [leave] closes this page. */
@Composable
internal fun alsoTold(
    host: AppPluginHost,
    message: MessageTarget,
    style: TextStyle,
    leave: () -> Unit,
) {
    val session = host.chatPlayback()?.session ?: return
    val frame by session.state.collectAsStateWithLifecycle()
    val rows = remember(frame, message, host) { frame.alsoTold(message, host.title.cast) }
    if (rows.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(start = INSET.dp, end = INSET.dp, bottom = INSET.dp)) {
        BasicText(host.lex.text(P61Words.ALSO_TOLD), Modifier.semantics { heading() }, style = style)
        for (row in rows) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = CHAT_TARGET_DP.dp).clickable(role = Role.Button) {
                    // A new game may have begun between the picture and the finger.
                    if (row in session.state.value.alsoTold(message, host.title.cast)) {
                        leave()
                        host.goTo(row)
                    }
                },
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicText(row.line, style = style.copy(color = Studio.colors.accent))
            }
        }
    }
}

private fun AppPluginHost.goTo(row: AlsoTold) {
    val chat = title.cast.threads.find { it.id == row.on } ?: return
    nav.push(AppRoute(chat.host, chat.id, row.seq.toLong()))
}
