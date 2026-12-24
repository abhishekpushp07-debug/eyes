package studio.apps.chat.info

import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.apps.chat.ChatHost
import studio.apps.chat.ChatPlugin
import studio.apps.chat.ChatRoute
import studio.apps.chat.anonymousContacts
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.media.liveMediaGrid
import studio.apps.chat.sessionAvatarStyle
import studio.apps.chat.thread.HeaderProjection
import studio.apps.chat.threadOrNull
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.isAnonymousNumber
import studio.ui.phone.plugin.maskedNumber
import studio.script.model.ir.InfoTarget as BoundRow

private const val GRID = 0L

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
            liveMediaGrid(host, id)
        }

        definition.kind == ThreadKind.GROUP -> {
            groupDetails(local, header.label, header.members, rowStyle)
        }

        else -> {
            val page = contactDetails(local, definition, header.label, items)
            contactInfoScreen(page, rowStyle) { local.nav.push(ChatRoute.Media(it, GRID)) }
        }
    }
}

@Composable
private fun groupDetails(
    host: ChatHost,
    group: ThreadLabel,
    members: List<String>,
    style: RowStyle,
) {
    val lex = host.lex
    val cast = host.title.cast
    val player = cast.contacts.singleOrNull { it.kind == ContactKind.ME } ?: return
    val projection =
        remember(host) {
            val words = GroupLexicon(lex, ::stamp)
            GroupProjection(words, cast.contacts, player.id)
        }
    val query = remember(host, group.id) { host.session.groupInfo(group.id) }
    val visible by query.collectAsStateWithLifecycle(initialValue = null)
    val interaction by host.session.interaction.collectAsStateWithLifecycle(initialValue = null)
    val details = visible?.let { projection.render(group, it, emptySet()) }
    if (details == null) {
        val roster = InfoSection(lex.text(LexKeys.CHAT_MEMBERS), members.map { InfoLine(it) })
        val basic = GroupInfo(group, "", null, listOf(roster))
        groupInfoScreen(basic, style, rememberScrollState(), InfoActions({}))
    } else {
        val choice = interaction
        val read = Target.Thread(group.id)
        val actions =
            InfoActions(
                read = {
                    if (choice?.actTargets?.contains(read) == true) host.intent(Intent.Play(Input.Act(read)))
                },
                answer =
                    if (choice?.tool == null) {
                        null
                    } else {
                        { row ->
                            val target = BoundRow(group.id, row.key)
                            if (visible?.target(row.key) == target) {
                                host.intent(Intent.Play(Input.Submit(choice.index, target)))
                            }
                        }
                    },
            )
        groupInfoScreen(details, style, rememberScrollState(), actions)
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
    val visible by host.session.threadRows.collectAsStateWithLifecycle(initialValue = null)
    val ids = visible.orEmpty().mapTo(hashSetOf()) { it.id }
    val groups = cast.threads.filter { it.kind == ThreadKind.GROUP && it.id in ids && peer?.id in it.members }
    val count = items.count { it is Item.Bubble && it.body !is Body.Text }
    val common = InfoSection(lex.text(LexKeys.CHAT_COMMON), groups.map { InfoLine(it.title) })
    val media = lex.text(LexKeys.CHAT_SHARED, "count" to count.toString())
    return ContactInfo.Known(label, maskedNumber(thread.title), null, media, common)
}

private fun stamp(time: studio.kernel.StoryInstant): String = time.date.format() + " · " + time.clock.format()
