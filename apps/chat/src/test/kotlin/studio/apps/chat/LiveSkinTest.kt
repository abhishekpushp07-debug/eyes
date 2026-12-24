package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.Receipt
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.list.threadRow
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.TypingSpeaker
import studio.apps.chat.thread.HeaderActions
import studio.apps.chat.thread.HeaderState
import studio.apps.chat.thread.threadHeader
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.Lexicons
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TypingProfile
import studio.ui.phone.plugin.PhoneHost
import studio.ui.phone.shell.PhoneNavigator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private typealias SkinOwner = PhoneHost<Unit, ThreadDef, Unit, ChatRoute, *, *>

private class SkinHost(
    override val title: ThreadDef,
    override val lex: Lexicon = Lexicons.defaults,
) : PhoneHost<Unit, ThreadDef, Unit, ChatRoute, Unit, Unit> {
    override val session = Unit
    override val services = Unit
    override val nav: PhoneNavigator<ChatRoute, Unit> get() = error("Unexpected navigation")

    override fun intent(intent: Unit): Unit = error("Unexpected story input")

    override fun cue(id: String): Unit = error("Unexpected cue")
}

// The row index, frame count and speaker names are test inputs.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LiveSkinTest {
    private val app = AppId("sample")
    private val thread = ThreadId("first")
    private val group = ThreadDef(thread, "Group", ThreadKind.GROUP, "Group", app)
    private val style = sampleStyle()
    private val actions = HeaderActions("Back", {}, {}, "Call", "Video")

    @Test
    fun bothPluginsReceiveUnfilteredTypingAndReceiptSignals() {
        for (kind in ChatKind.entries) {
            val type = if (kind == ChatKind.CHAT) ThreadKind.CHAT else ThreadKind.SMS
            val definition = ThreadDef(thread, "One", type, "One", app)
            val plugin = ChatPlugin.fromManifest(app, kind, listOf(definition))
            val host = SkinHost(definition)
            val typing = mutableStateOf(false)
            val label = ThreadLabel(thread, type, definition.title)
            val data = mutableStateOf(sampleRow(0).copy(label = label))
            val sms = kind == ChatKind.MESSAGES
            withConversation(content = {
                plugin.chatContent(host, ChatRoute.List, { _, _ -> data }) { _, _, row ->
                    threadRow(row.value, typing, style, RowActions({}))
                }
            }) { view ->
                val initial = view.captureChat()
                data.value = data.value.copy(receipt = Receipt.READ)
                view.settleChat()
                assertEquals(sms, initial.sameAs(view.captureChat()))
                typing.value = true
                view.settleChat()
                assertEquals(sms, initial.sameAs(view.captureChat()))
                val expected = if (sms) data.value.preview else style.typing
                assertEquals(
                    style.describe(data.value, expected),
                    view.chatNodes().mapNotNull { it.chatLabel() }.single(),
                )
            }
        }
    }

    @Test
    fun groupHeadingAndPreviewTrackSpeakerChangesWhileTypingStaysActive() {
        val words =
            Lexicon(
                mapOf(
                    "chat.typing.one" to "{name} writes",
                    "chat.typing.pair" to "{second} and {first} write",
                ),
            )
        val host = SkinHost(group, Lexicon.layered(Lexicons.defaults, words))
        val plugin = ChatPlugin.fromManifest(app, ChatKind.CHAT, listOf(group))
        val presence = TypingPresence(thread, true, host.lex)
        val first = TypingSpeaker(ContactId("one"), "A", TypingProfile())
        val second = TypingSpeaker(ContactId("two"), "B", TypingProfile())
        val row = sampleRow(0).copy(label = ThreadLabel(thread, group.kind, group.title))
        val base = HeaderState(row.label)
        val header = derivedStateOf { presence.frame.value.header(base) }
        withConversation(content = {
            plugin.chatContent(host, ChatRoute.Thread(thread), { _, _ -> presence }) { current, _, state ->
                val live = state.frame.value.style(style)
                Column {
                    threadHeader(header, live, ChatStrings(current.lex).header, actions)
                    threadRow(row, state.preview, live, RowActions({}))
                }
            }
        }) { view ->
            presence.update(thread, listOf(first), true)
            view.settleChat(1)
            view.assertLabels("Group, A writes", "Group, A writes, 0 unread")
            presence.update(thread, listOf(first, second), true)
            view.settleChat(1)
            view.assertLabels("Group, B and A write", "Group, B and A write, 0 unread")
            presence.update(thread, emptyList(), true)
            view.settleChat(1)
            view.assertLabels("Group", "Group, Preview 0, 0 unread")
        }
    }

    private fun ComposeView.assertLabels(
        heading: String,
        row: String,
    ) {
        val labels = chatNodes().mapNotNull { it.chatLabel() }
        assertTrue(heading in labels)
        assertTrue(row in labels)
    }

    @Test
    fun changingHostsAtTheSameDestinationDisposesThePreviousVisit() {
        val plugin = ChatPlugin.fromManifest(app, ChatKind.CHAT, listOf(group))
        val first: SkinOwner = SkinHost(group)
        val second: SkinOwner = SkinHost(group)
        val current = mutableStateOf(first)
        val mounted = mutableListOf<SkinOwner>()
        val disposed = mutableListOf<SkinOwner>()
        withConversation(content = {
            plugin.chatContent(current.value, ChatRoute.Thread(thread), { host, _ -> host }) { _, _, owner ->
                DisposableEffect(Unit) {
                    mounted.add(owner)
                    onDispose { disposed.add(owner) }
                }
            }
        }) { view ->
            assertEquals(listOf(first), mounted)
            current.value = second
            view.settleChat()
            assertEquals(listOf(first), disposed)
            assertEquals(listOf(first, second), mounted)
        }
        assertEquals(mounted, disposed)
    }
}
