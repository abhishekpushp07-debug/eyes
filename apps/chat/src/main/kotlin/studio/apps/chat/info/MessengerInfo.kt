package studio.apps.chat.info

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import studio.apps.chat.ChatHost
import studio.apps.chat.ChatPlugin
import studio.apps.chat.ChatRoute
import studio.apps.chat.ChatServices
import studio.apps.chat.anonymousContacts
import studio.apps.chat.chatPlayback
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.media.gridKind
import studio.apps.chat.media.liveMediaGrid
import studio.apps.chat.media.mediaAction
import studio.apps.chat.sessionAvatarStyle
import studio.apps.chat.thread.HeaderProjection
import studio.apps.chat.threadOrNull
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.ir.VisibleInfo
import studio.ui.kit.Studio
import studio.ui.kit.tokens.minimumTouchTarget
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.isAnonymousNumber
import studio.ui.phone.plugin.maskedNumber
import studio.ui.phone.shell.rememberAsked
import studio.ui.phone.shell.rememberSubmission

private const val GRID = 0L
private const val REMAINING = 1f

/** Resolve the live identity again when a sheet opens. An old menu cannot restore a hidden membership. */
@Composable
internal fun ChatPlugin.messengerInfo(
    host: AppPluginHost,
    local: ChatHost,
    route: ChatRoute,
    style: RowStyle,
) {
    val id = route.threadOrNull()?.takeIf { it in threads } ?: return
    val definition =
        host.title.cast.threads
            .singleOrNull { it.id == id && it.host == appId } ?: return
    val rows = remember(host, id) { host.session.timeline(OpContext.InThread(id)) }
    val frame by rows.collectAsStateWithLifecycle(initialValue = null)
    val items = frame?.items ?: return
    val header = remember(definition, host) { HeaderProjection(definition, host.title.cast) }.project(items) ?: return
    val rowStyle = remember(style, local) { sessionAvatarStyle(local, style) }
    when {
        route is ChatRoute.Media -> {
            liveMediaGrid(host, id) { seq -> local.nav.push(ChatRoute.Thread(id, seq)) }
        }

        definition.kind == ThreadKind.GROUP -> {
            Column {
                Box(Modifier.weight(REMAINING, fill = false)) {
                    groupDetails(host, header.label, header.members, rowStyle)
                }
                val open =
                    Modifier
                        .fillMaxWidth()
                        .minimumTouchTarget()
                        .mediaAction {
                            local.nav.push(ChatRoute.Media(id, GRID))
                        }.padding(Studio.dimens.space12)
                BasicText(local.sharedCount(items), open, style = rowStyle.palette.title)
            }
        }

        else -> {
            val page = contactDetails(local, definition, header.label, items)
            contactInfoScreen(page, rowStyle) { local.nav.push(ChatRoute.Media(it, GRID)) }
        }
    }
}

@Composable
private fun ChatPlugin.groupDetails(
    host: AppPluginHost,
    group: ThreadLabel,
    members: List<String>,
    style: RowStyle,
) {
    val lex = host.lex
    val cast = host.title.cast
    val projection = remember(cast, lex) { cast.groupProjection(lex) } ?: return
    val profile =
        remember(group, members, lex) {
            val roster = InfoSection(lex.text(LexKeys.CHAT_MEMBERS), members.map { InfoLine(it) })
            GroupProfile(group, emptySet(), GroupInfo(group, "", null, listOf(roster)))
        }
    val owner = host.chatPlayback()?.session
    val interaction by host.session.interaction.collectAsStateWithLifecycle(initialValue = null)
    val filter = (host.services as? ChatServices)?.groupFilter
    CompositionLocalProvider(LocalGroupFilter provides filter) {
        sessionGroupInfo(host.session, profile, projection, style) { source ->
            val thread = Target.Thread(group.id)
            val read = {
                if (interaction?.actTargets?.contains(thread) == true) host.intent(Intent.Play(Input.Act(thread)))
            }
            owner?.rowAnswers(source, read) ?: InfoActions(read)
        }
    }
}

/** The rows of this page as answers. They stay the same as long as the page and the question do, and so does the asking. */
@Composable
private fun TitleSession.rowAnswers(
    source: VisibleInfo,
    read: () -> Unit,
): InfoActions {
    val frame = state.collectAsStateWithLifecycle().value
    val send = rememberSubmission(frame)
    val asked =
        key(source) {
            rememberAsked(frame) { now ->
                now.interaction?.takeIf { selectors.canAnswerInfo(it, source) }?.index
            }
        }
    return remember(source, send, asked) {
        if (send == null || asked == null) return@remember InfoActions(read)
        val open = { source.takeIf { state.value.stillAsks(asked) } }
        InfoAnswerable(source, asked, open).actions(read) { row -> send { row } }
    }
}

@Composable
private fun contactDetails(
    host: ChatHost,
    thread: ThreadDef,
    label: ThreadLabel,
    items: List<Item>,
): ContactInfo {
    val cast = host.title.cast
    val lex = host.lex
    if (thread.isAnonymousNumber(cast.anonymousContacts())) {
        return ContactInfo.Unknown(maskedNumber(thread.title), lex.text(LexKeys.CHAT_UNKNOWN))
    }
    val peer = cast.contacts.singleOrNull { it.kind == ContactKind.PERSON && it.id in thread.members }
    val query =
        remember(host, peer) {
            cast.commonGroups(peer?.id) { id -> host.session.timeline(OpContext.InThread(id)).map { it.items } }
        }
    val groups by query.collectAsStateWithLifecycle(initialValue = emptyList())
    val common = InfoSection(lex.text(LexKeys.CHAT_COMMON), groups)
    val media = host.sharedCount(items)
    return ContactInfo.Known(label, maskedNumber(thread.title), null, media, common)
}

private fun ChatHost.sharedCount(items: List<Item>): String {
    val count = items.count { it is Item.Bubble && it.body.gridKind() != null }
    return lex.text(LexKeys.CHAT_SHARED, "count" to count.toString())
}
