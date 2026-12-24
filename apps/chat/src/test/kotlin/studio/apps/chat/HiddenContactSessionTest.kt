package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ConversationCells
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.threadRow
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.TypingSpeaker
import studio.apps.chat.thread.HeaderActions
import studio.apps.chat.thread.HeaderProjection
import studio.apps.chat.thread.threadHeader
import studio.engine.query.ConversationRow
import studio.engine.query.ThreadRow
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.Lexicons
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.SysEvent
import studio.ui.phone.plugin.isAnonymousNumber
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // One synthetic preview and one explicit presence pill.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HiddenContactSessionTest {
    private val app = AppId("chat")
    private val id = ThreadId("thread")
    private val caller =
        Contact(ContactId("caller"), "Hidden", kind = ContactKind.UNKNOWN_NUMBER, avatar = AssetId("unexpected"))
    private val peer = Contact(ContactId("peer"), "Visible")
    private val me = Contact(ContactId("me"), "Player", kind = ContactKind.ME)
    private val cast = Cast(listOf(me, caller, peer))
    private val unknown = cast.anonymousContacts()
    private val words = ChatStrings(Lexicons.defaults)
    private val header = HeaderActions("Back", {}, {}, "Call", "Video")

    @Test
    fun groupedMembershipAndSharedTypingDropAnonymousNames() {
        val group = ThreadDef(id, "Group", ThreadKind.GROUP, "Team", app, listOf(me.id, caller.id, peer.id), true)
        assertFalse(group.isAnonymousNumber(unknown))
        val state = checkNotNull(HeaderProjection(group, cast).project(emptyList()))
        assertTrue(state.members == listOf(me.name, "••••", peer.name))
        val typing = TypingPresence(id, true, Lexicons.defaults)
        val hidden = TypingSpeaker(caller.id, caller.name, caller.typing)
        val visible = TypingSpeaker(peer.id, peer.name, peer.typing)
        typing.update(id, listOf(hidden), true)
        assertFalse(typing.visibleFrame(unknown).active)
        typing.update(id, listOf(hidden, visible), true)
        val frame = typing.visibleFrame(unknown)
        assertTrue(frame.speakers == listOf(visible))
        assertTrue(frame.subtitle == typing.description(visible))
        val style = frame.style(sampleStyle())
        withConversation(content = {
            Column {
                threadHeader(mutableStateOf(state), style, words.header, header)
                threadHeader(mutableStateOf(frame.header(state)), style, words.header, header)
            }
        }) { view ->
            val labels = view.chatNodes().mapNotNull { it.chatLabel() }
            assertTrue(labels.none { caller.name in it })
            assertTrue(labels.any { "••••" in it })
            assertTrue(labels.any { typing.description(visible) in it })
        }
    }

    @Test
    fun directPresenceTitlePortraitAndTypingAreSuppressedForTheSameCaller() {
        val plugin = ChatPlugin(app, ChatKind.CHAT, mapOf(id to app))
        val raw = "+0000000000"
        val source = ThreadRow(id, raw, ThreadKind.CHAT, "Preview", 1, null, true, null)
        val direct = ThreadDef(id, raw, ThreadKind.CHAT, raw, app, listOf(me.id, caller.id), true)
        assertTrue(direct.isAnonymousNumber(unknown))
        val online = Item.Pill(1, null, SysEvent("presence.online", mapOf("who" to caller.name)))
        val state = checkNotNull(HeaderProjection(direct, cast).project(listOf(online)))
        val cells = ConversationCells(plugin, words.kinds, setOf(id))
        cells.update(listOf(ConversationRow(source, caller.avatar, "", false, null, caller.name, null)))
        val cell = cells.order.value.single()
        assertTrue(cell.row.value.label == state.label && state.label.title == "••••")
        assertNull(state.label.avatar)
        assertFalse(state.online || cell.typing.value)
        val style = words.kinds.style(state.label.kind, sampleStyle(), Color.Blue)
        withConversation(content = {
            Column {
                threadHeader(mutableStateOf(state), style, words.header, header)
                threadRow(cell.row.value, cell.typing, style, RowActions({}))
            }
        }) { view ->
            val labels = view.chatNodes().mapNotNull { it.chatLabel() }
            assertTrue(labels.none { raw in it || caller.name in it })
            assertTrue(labels.count { "••••" in it } == 2)
        }
    }
}
