package studio.apps.chat.composer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import studio.apps.chat.anonymousContacts
import studio.engine.query.Watch
import studio.engine.session.SessionState
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.plugin.isAnonymousNumber
import studio.ui.phone.plugin.maskedNumber

private const val ICON = 22
private const val ALL_LINES = 8

/** The question "which way" looks like any message that waits to be sent. [strip] is for words that cannot go out here. */
@Composable
internal fun channelComposer(
    host: AppPluginHost,
    state: SessionState,
    sender: LiveSending,
    strip: @Composable () -> Unit,
) {
    val channel = remember(state, sender.thread) { state.channelField(sender.thread) } ?: return strip()
    val style = studioComposerStyle()
    val lexicon = host.lex
    val words =
        remember(channel, lexicon, sender.thread) {
            val send = channel.send(lexicon, host.title.cast.nameOf(sender.thread))
            ComposerWords("", send, send) { lexicon.text(LexKeys.LIVE_MESSAGE, "body" to it) }
        }
    val another = remember(channel, lexicon) { channel.another(lexicon) }
    val actions =
        TwoButtons({ sender.sendHere(state, channel) }, Studio.reduceMotion, another) {
            if (sender.canOpen(state)) host.openWays(state)
        }
    composer(remember(channel) { mutableStateOf(ComposerState.Ready(channel.words)) }, words, style, actions)
}

internal class TwoButtons(
    send: () -> Unit,
    reduceMotion: Boolean,
    another: String?,
    openWays: () -> Unit,
) : ComposerActions(send, reduceMotion) {
    /** He decides about these words, so he reads all of them, and beside two buttons they need more lines. */
    override val lines: Int = ALL_LINES
    override val beside: @Composable () -> Unit = {
        if (another != null) waysButton(another, studioComposerStyle().accent, openWays)
    }
}

/** One tap. The sheet covers this page and takes the focus from it, so nothing can be sent behind the sheet. */
private fun LiveSending.sendHere(
    drawn: SessionState,
    channel: ChannelField,
) {
    val current = playback.session.state.value
    if (visible() && current.view === drawn.view) Watch.send(playback.session, current, channel.here)
}

private fun AppPluginHost.openWays(state: SessionState) {
    val question = state.interaction ?: return
    nav.showSurface(SurfaceRequest(question.tool ?: return, question))
}

/** The name in the header above, also when that is only a number. */
internal fun Cast.nameOf(thread: ThreadId): String {
    val known = threads.firstOrNull { it.id == thread } ?: return ""
    return if (known.isAnonymousNumber(anonymousContacts())) maskedNumber(known.title) else known.title
}

@Composable
private fun waysButton(
    label: String,
    tint: Color,
    open: () -> Unit,
) {
    Box(
        Modifier
            .size(CHAT_TARGET_DP.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = open)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Swap, null, Modifier.size(ICON.dp), tint) }
}

/** Send was pressed once, here or on the sheet. The message leaves as soon as the page is there and the story has reached it. */
@Composable
internal fun sendsItself(actions: ComposerActions) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(actions, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { actions.tap() }
    }
}
