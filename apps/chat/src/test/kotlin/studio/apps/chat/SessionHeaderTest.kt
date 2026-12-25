package studio.apps.chat

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.RowStyle
import studio.apps.chat.thread.HeaderProjection
import studio.apps.chat.thread.sessionHeader
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TypingProfile
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// The fixture uses fixed story minutes, 50 distinct messages and a bounded virtual clock.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SessionHeaderTest {
    private val sample = ArtworkEpisode()
    private val thread = sample.thread
    private val app = AppId("chat")
    private val peer = Contact(ContactId("visitor"), "Visitor Lane", typing = TypingProfile(indicator = false))
    private val me = Contact(ContactId("player"), "Player", kind = ContactKind.ME)
    private val third = Contact(ContactId("other"), "Other")
    private val definition = ThreadDef(thread, "Demo", ThreadKind.CHAT, "Demo", app, listOf(me.id, peer.id))
    private val cast = Cast(listOf(me, peer, third), listOf(definition))
    private val title = sample.titlePack.copy(cast = cast, lexicon = mapOf(LexKeys.CHAT_ONLINE to "Available"))
    private val actions = HeaderRoutes()
    private val plugin = ChatPlugin.fromManifest(app, ChatKind.CHAT, cast.threads)
    private val style = sampleStyle()
    private var draws = 0
    private val header = RowStyle(style.palette, { SideEffect { draws++ } }, style.typing, style.describe)

    private fun session(written: String = "11:42"): MediaSession {
        val fields = mapOf("who" to peer.name)
        val ops =
            buildList {
                add(Op.Enter(OpContext.InThread(thread)))
                add(Op.Sys(SysEvent("presence.online", fields), StoryInstant(10)))
                repeat(50) { add(Op.Say(peer.id, Body.Text("Message $it"), StoryInstant(11L + it))) }
                add(Op.Sys(SysEvent("presence.seen", fields + ("when" to written)), StoryInstant(61)))
                add(Op.Say(me.id, Body.Text("Send")))
                add(Op.Lock("Finish", true))
            }
        val pack = EpisodePack(sample.pack.header, ops)
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    }

    @Test
    fun fiftyRevealsKeepOneLiveHeaderAndPresenceChangesWaitForTheirPills() =
        session().use { time ->
            time.advanceUntilIdle()
            val owner = time.director
            val notice =
                owner.state.value.director.notices
                    .single()
            SessionPhoneHost(owner, title, actions, Unit) {}.use { host ->
                withConversation(content = { plugin.sessionHeader(host, thread, header) }) { view ->
                    assertEquals(0, owner.state.value.view.revealed)
                    val nodes = view.chatNodes()
                    assertTrue(nodes.any { it.chatLabel() == definition.title })
                    val back = nodes.single { it.chatLabel() == host.lex.text(LexKeys.CHAT_BACK) }
                    assertTrue(back.config[SemanticsActions.OnClick].action?.invoke() == true)
                    assertTrue(actions.wentBack)
                    host.intent(Intent.Unlock(notice))
                    reveal(time, view, 1)
                    assertTrue(view.chatNodes().any { it.chatLabel()?.contains("Available") == true })
                    val before = draws
                    assertTrue(before > 0)
                    for (seq in 2..51) {
                        reveal(time, view, seq)
                        assertEquals(before, draws)
                    }
                    reveal(time, view, 52)
                    val heading = view.chatNodes().single { it.chatLabel()?.contains("11:42") == true }
                    assertTrue(heading.config[SemanticsActions.OnClick].action?.invoke() == true)
                    assertEquals(ChatRoute.Info(thread), actions.info)
                }
            }
        }

    @Test
    fun installedHeaderRetainsTheWrittenLastSeenPunctuation() =
        session("20.52").use { time ->
            time.advanceUntilIdle()
            val owner = time.director
            SessionPhoneHost(owner, title, actions, Unit) {}.use { host ->
                withConversation(content = { plugin.sessionHeader(host, thread, header) }) { view ->
                    val notice =
                        owner.state.value.director.notices
                            .single()
                    host.intent(Intent.Unlock(notice))
                    reveal(time, view, 52)
                    assertTrue(view.chatNodes().any { it.chatLabel()?.contains("20.52") == true })
                }
            }
        }

    private fun reveal(
        time: MediaSession,
        view: ComposeView,
        seq: Int,
    ) {
        val end = time.nowMs + 60_000L
        while (time.director.state.value.view.revealed < seq && time.nowMs < end) time.advance(25L)
        assertEquals(seq, time.director.state.value.view.revealed)
        view.settleChat()
    }

    @Test
    fun groupChangesUseTheVisibleMembershipAndDoNotSurviveAnOlderPrefix() {
        val group = ThreadDef(thread, "Group", ThreadKind.GROUP, "Team", app, listOf(me.id))
        val cursor = HeaderProjection(group, cast)
        val created = pill(1, "group.created", "members" to "You,Visitor")
        val added = pill(2, "group.added", "target" to third.name)
        val left = pill(3, "group.left", "who" to "+91 ••••• ••001 Visitor")
        assertEquals(group.title, cursor.project(emptyList(), open = true)?.label?.title)
        assertNull(cursor.project(emptyList()))
        assertEquals(listOf(me.name, peer.name), cursor.project(listOf(created))?.members)
        assertEquals(listOf(me.name, peer.name, third.name), cursor.project(listOf(created, added))?.members)
        assertEquals(listOf(me.name, third.name), cursor.project(listOf(created, added, left))?.members)
        assertEquals(listOf(me.name, peer.name), cursor.project(listOf(created))?.members)
        val replacement = pill(1, "group.created", "members" to third.name)
        assertEquals(listOf(third.name), cursor.project(listOf(replacement))?.members)
    }

    @Test
    fun privateAndUnrelatedContactsCannotSupplyPresence() {
        val online = pill(1, "presence.online", "who" to third.name)
        val contact = HeaderProjection(definition, cast)
        assertEquals(false, contact.project(listOf(online))?.online)
        val anonymous = ThreadDef(thread, "Masked", ThreadKind.UNKNOWN_NUMBER, peer.name, app, listOf(peer.id))
        val hidden = HeaderProjection(anonymous, cast)
        val row = checkNotNull(hidden.project(listOf(pill(1, "presence.online", "who" to peer.name))))
        assertEquals("••••", row.label.title)
        assertEquals(false, row.online)
        assertNull(row.label.avatar)
    }

    private fun pill(
        seq: Int,
        kind: String,
        field: Pair<String, String>,
    ) = Item.Pill(seq, null, SysEvent(kind, mapOf(field)))

    private class HeaderRoutes : PhoneNavigator<ChatRoute, String> {
        var info: ChatRoute? = null
        var wentBack = false

        override fun push(route: ChatRoute) {
            info = route
        }

        override fun back() {
            wentBack = true
        }

        override fun home() = Unit

        override fun open(
            app: AppId,
            route: ChatRoute,
        ) = Unit

        override fun showSurface(request: String) = Unit
    }
}
