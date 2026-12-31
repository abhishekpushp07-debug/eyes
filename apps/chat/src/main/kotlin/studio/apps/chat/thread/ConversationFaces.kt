package studio.apps.chat.thread

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import studio.apps.chat.ChatKind
import studio.apps.chat.ChatPlugin
import studio.apps.chat.ChatRoute
import studio.apps.chat.ChatStrings
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.PlayedHost
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.list.excerpt
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.rememberChatStyle
import studio.apps.chat.sessionAvatarStyle
import studio.apps.chat.withSkin
import studio.engine.phone.Phones
import studio.engine.query.Selectors
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.ImageServices
import studio.ui.phone.plugin.PhoneHost
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.maskedNumber
import studio.ui.phone.shell.PhoneNavigator

/**
 * Conversations and people as the headers of the chats show them, for a page outside the chats: the same picture, the same
 * name and the same line under it, signs included. Nothing in them can be pressed.
 */
@Stable
public class ConversationFaces(
    title: TitlePack,
    private val owner: TitleSession,
    images: ImageServices?,
) {
    private val cast = title.cast
    private val kinds = title.manifest.apps.associate { it.id to it.kind }
    private val host by lazy(LazyThreadSafetyMode.NONE) {
        FaceHost(SessionPhoneHost(owner, title, Nowhere, images) {}, ChatPlayback(owner, owner.state.value.playback))
    }

    /** [last] is one more line, and the last thing that is read out. */
    @Composable
    public fun Conversation(
        thread: ThreadId,
        last: String,
    ) {
        val definition = remember(thread) { cast.threads.firstOrNull { it.id == thread } } ?: return
        val plugin = remember(definition) { plugin(definition.host) }
        plugin.withSkin {
            plugin.liveHeader(
                host,
                definition,
                rememberChatStyle(cast, host.lex, HEADER_AVATAR_DP).row,
            ) { state, style, words ->
                CompositionLocalProvider(LocalSign provides host.shownSign(thread)) { face(state, style, words, last) }
            }
        }
    }

    /** Only who it is. How she is reached does not matter when she stands there. */
    @Composable
    public fun Person(
        contact: ContactId,
        last: String,
    ) {
        val person = remember(contact) { cast.contacts.firstOrNull { it.id == contact } } ?: return
        val home =
            remember(contact) {
                val chats = cast.threads.filter { it.belongsTo(person) }
                chats.firstOrNull { Phones.holds(owner.state.value, OpContext.InThread(it.id)) } ?: chats.firstOrNull()
            }
        val name = if (person.kind == ContactKind.UNKNOWN_NUMBER) maskedNumber(person.name) else person.name
        val label = ThreadLabel(home?.id ?: ThreadId(contact.value), home?.kind ?: ThreadKind.CHAT, name, person.avatar)
        val plugin = remember(home) { plugin(home?.host ?: AppId("chat")) }
        plugin.withSkin {
            val style = plugin.sessionAvatarStyle(host, rememberChatStyle(cast, host.lex, HEADER_AVATAR_DP).row)
            val words = remember { ChatStrings(host.lex).header }
            spoken(words.heading(name, last)) {
                headerFace(label, style, { wholeName(it, style) }) { excerpt(last, style.palette.detail) }
            }
        }
    }

    private fun plugin(app: AppId): ChatPlugin {
        val kind = if (kinds[app] == ChatKind.MESSAGES.name.lowercase()) ChatKind.MESSAGES else ChatKind.CHAT
        return ChatPlugin.fromManifest(app, kind, cast.threads)
    }

    private fun ThreadDef.belongsTo(person: Contact): Boolean =
        kind in DIRECT && members.filterNot { id -> cast.contacts.any { it.id == id && it.kind == ContactKind.ME } } ==
            listOf(person.id)
}

private class FaceHost(
    phone: SessionPhoneHost<ChatRoute, Any?, ImageServices?>,
    override val playback: ChatPlayback,
) : PhoneHost<Selectors, TitlePack, Intent, ChatRoute, Any?, ImageServices?> by phone,
    PlayedHost

private val DIRECT = setOf(ThreadKind.CHAT, ThreadKind.SMS)

@Composable
private fun face(
    state: State<HeaderState>,
    style: RowStyle,
    words: ChatStrings,
    last: String,
) {
    val data = state.value
    val skin = LocalChatSkin.current
    val under = data.under(data.subtitle(skin, words.header, style.typing), skin, words.header)
    val said = words.header.heading(data.label.title, under.spoken)
    spoken(words.header.heading(said, last)) {
        headerFace(data.label, style, { wholeName(it, style) }) {
            if (under.shown.isNotEmpty()) presenceText(under, style.palette.detail, rim = false)
            excerpt(last, style.palette.detail)
        }
    }
}

/** A page of faces has room below, so two people whose names begin alike can be told apart. */
@Composable
private fun wholeName(
    name: String,
    style: RowStyle,
) = Text(name, style = style.palette.title)

@Composable
private fun spoken(
    text: String,
    content: @Composable RowScope.() -> Unit,
) {
    val said = Modifier.clearAndSetSemantics { contentDescription = text }
    Row(said, verticalAlignment = Alignment.CenterVertically, content = content)
}

private object Nowhere : PhoneNavigator<ChatRoute, Any?> {
    override fun open(
        app: AppId,
        route: ChatRoute,
    ) = Unit

    override fun push(route: ChatRoute) = Unit

    override fun back() = Unit

    override fun home() = Unit

    override fun showSurface(request: Any?) = Unit
}
