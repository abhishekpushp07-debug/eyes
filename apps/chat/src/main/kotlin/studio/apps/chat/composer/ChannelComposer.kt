package studio.apps.chat.composer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.anonymousContacts
import studio.apps.chat.thread.tellsOnline
import studio.engine.query.Watch
import studio.engine.session.SessionState
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.words.P53Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.plugin.isAnonymousNumber
import studio.ui.phone.plugin.maskedNumber
import studio.ui.phone.shell.LocalToolMemory
import studio.ui.phone.shell.ToolMemory

private const val ICON = 22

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
    val signed = host.title.cast.tellsOnline(sender.thread) && Watch.sign(state, sender.thread) != null
    val words =
        remember(channel, lexicon, sender.thread, signed) {
            val send = channel.send(lexicon, host.title.cast.nameOf(sender.thread))
            val message = if (signed) P53Words.NOT_SENT else LexKeys.LIVE_MESSAGE
            ComposerWords("", send, send) { lexicon.text(message, "body" to it) }
        }
    val another = remember(channel, lexicon) { channel.another(lexicon) }
    val actions =
        TwoButtons({ sender.sendHere(state, channel) }, Studio.reduceMotion, another) {
            if (sender.canOpen(state)) host.openWays(state)
        }
    val typed = typedUntilTheSign(channel.words, signed, host.title.letterMs(state.director.pace))
    LocalToolMemory.current.keep(state, "words:${state.interaction?.index}") { composer(typed, words, style, actions) }
}

/** How far he has moved long words outlives everything that takes the phone off the screen. */
@Composable
private fun ToolMemory?.keep(
    state: SessionState,
    name: String,
    field: @Composable () -> Unit,
) = if (this == null) field() else Page(state, name, field)

/** Only where the header shows the sign. A composer that stops without one would be a fault to him. */
@Composable
private fun Cast.tellsOnline(thread: ThreadId): Boolean {
    val kind = threads.firstOrNull { it.id == thread }?.kind ?: return false
    return LocalChatSkin.current.tellsOnline(kind)
}

internal class TwoButtons(
    send: () -> Unit,
    reduceMotion: Boolean,
    another: String?,
    openWays: () -> Unit,
) : ComposerActions(send, reduceMotion) {
    override val reads: Boolean = true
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
