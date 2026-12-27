package studio.apps.chat

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ListMotion
import studio.apps.chat.list.SessionListStyle
import studio.apps.chat.list.sessionThreadList
import studio.apps.chat.live.ConversationFocus
import studio.apps.chat.live.VisitViewport
import studio.apps.chat.live.observeVisitViewport
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.AttentionMode
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.notify.trackReadExposure
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// The test uses a two-thread synthetic script and the exact 299 ms / 300 ms boundary.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LiveSessionThreadListTest {
    private val fixture = ArtworkEpisode()
    private val original = fixture.titlePack
    private val first = original.cast.threads.single()
    private val next = ThreadId("second")
    private val definition = ThreadDef(next, "Team", ThreadKind.GROUP, "Team", first.host, first.members)
    private val cast = Cast(original.cast.contacts, listOf(first, definition))
    private val plugin = ChatPlugin.fromManifest(first.host, ChatKind.CHAT, cast.threads)
    private val scroll = LazyListState()
    private val style = SessionListStyle(sampleStyle(), Color.Blue, ListMotion(MotionTokens.Reduced, Color.White))
    private val display = MutableStateFlow(emptySet<Long>())
    private val routes = Routes()

    private fun titleFor(mode: AttentionMode): TitlePack {
        val manifest =
            original.manifest.run {
                TitleManifest(id, name, version, engineApi, seasons = seasons, attention = mode)
            }
        return original.copy(cast = cast, manifest = manifest)
    }

    private fun playing(title: TitlePack): MediaSession {
        val peer = cast.contacts.single { it.kind == ContactKind.PERSON }
        val player = cast.contacts.single { it.kind == ContactKind.ME }
        val script =
            listOf(
                Op.Enter(OpContext.InThread(first.id)),
                Op.Say(peer.id, Body.Text("Earlier"), StoryInstant(60L)),
                Op.Hold(1),
                Op.Enter(OpContext.InThread(next)),
                Op.Say(peer.id, Body.Text("Arrival"), StoryInstant(61L)),
                Op.Hold(1),
                Op.Say(player.id, Body.Text("Continue")),
                Op.Lock("Finished", true),
            )
        val pack = EpisodePack(fixture.pack.header, script)
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    }

    @Test
    fun aNewConversationRisesAndOnlyEarnsAReadAfterTheVisibleVisit() = visitSecond(AttentionMode.FREE)

    @Test
    fun aWaitingPreviewStaysUnreadAndEmptyUntilTheVisit() = visitSecond(AttentionMode.FOLLOW)

    @Test
    fun aPressBeforeTheNewRowFadesInCannotOpenTheChatOrItsMenu() {
        val title = titleFor(AttentionMode.FREE)
        playing(title).use { time ->
            time.advance(0L)
            SessionPhoneHost(time.director, title, routes, Unit) {}.use { host ->
                host.intent(Intent.Unlock())
                val menu = mutableListOf<ThreadId>()
                withConversation(content = { plugin.sessionThreadList(host, scroll, style, menu::add) }) { view ->
                    publishSecond(view, time, AttentionMode.FREE)
                    view.settleChat(2)
                    val firstSlot = scroll.layoutInfo.visibleItemsInfo.first()
                    assertEquals(next.value, firstSlot.key)
                    val row = view.chatNodes().single { it.chatLabel()?.contains("Arrival") == true }
                    val tap = checkNotNull(row.config[SemanticsActions.OnClick].action)
                    val hold = checkNotNull(row.config[SemanticsActions.OnLongClick].action)
                    assertFalse(tap())
                    assertFalse(hold())
                    val center = Offset(view.width / 2f, firstSlot.size / 2f)
                    val finger = TimelineFinger(view, center)
                    view.settleChat(6)
                    finger.lift()
                    assertEquals(ChatRoute.List, routes.current.value)
                    assertFalse(tap())
                    assertFalse(hold())
                    assertTrue(menu.isEmpty())
                    assertNull(time.director.state.value.readThrough[next])
                    TimelineFinger(view, center).lift()
                    assertEquals(ChatRoute.Thread(next), routes.current.value)
                }
            }
        }
    }

    private fun visitSecond(mode: AttentionMode) {
        val title = titleFor(mode)
        playing(title).use { time ->
            time.advance(0L)
            val session = time.director
            val playback = session.state.value.playback
            val reader = time.scope.launch { session.trackReadExposure(next, playback, time.clock, display) }
            val visit =
                VisitViewport(next) { rows ->
                    try {
                        rows.collect { display.value = it }
                    } finally {
                        display.value = emptySet()
                    }
                }
            SessionPhoneHost(session, title, routes, Unit) {}.use { host ->
                host.intent(Intent.Unlock())
                if (mode == AttentionMode.FOLLOW) host.intent(Intent.Focus(OpContext.InThread(first.id)))
                withConversation(content = {
                    when (routes.current.value) {
                        ChatRoute.List -> plugin.sessionThreadList(host, scroll, style)
                        else -> visibleConversation(visit, session)
                    }
                }) { view ->
                    publishSecond(view, time, mode)
                    checkFade(view)
                    enter(view, time, host)
                    host.nav.back()
                    view.layoutChat()
                    val labels = view.chatNodes().mapNotNull { it.chatLabel() }
                    assertTrue(labels.first().contains("Arrival") && !labels.first().contains("unread"))
                    assertTrue(labels.last().contains("Earlier") && labels.last().contains("1 unread"))
                }
            }
            reader.cancel()
        }
    }

    private fun publishSecond(
        view: ComposeView,
        time: MediaSession,
        mode: AttentionMode,
    ) {
        val deadline = time.nowMs + 20_000L
        val state = time.director.state
        while (state.value.view.revealed < 1 && time.nowMs < deadline) time.advance(10L)
        view.layoutChat()
        assertTrue("Earlier" in view.chatNodes().mapNotNull { it.chatLabel() }.single())
        awaitArrival(time, mode, deadline)
    }

    private fun checkFade(view: ComposeView) {
        view.layoutChat()
        val arriving = view.captureChat()
        view.settleChat(18)
        val settled = view.captureChat()
        assertFalse(arriving.sameAs(settled), "The new row should fade in even with reduced motion")
        arriving.recycle()
        settled.recycle()
        val pending = view.chatNodes().firstNotNullOf { it.chatLabel() }
        assertTrue("Arrival" in pending && "1 unread" in pending)
    }

    private fun awaitArrival(
        time: MediaSession,
        mode: AttentionMode,
        deadline: Long,
    ) {
        val state = time.director.state
        val thread = OpContext.InThread(next)
        while (state.value.director.notices
                .none { it.seq == 2 } && time.nowMs < deadline
        ) {
            assertEquals(1, state.value.view.revealed)
            assertTrue(
                state.value.view
                    .items(thread)
                    .isEmpty(),
            )
            time.advance(10L)
        }
        // Free mode delivers the message with its notice. Follow mode waits for focus.
        assertTrue(
            state.value.director.notices
                .any { it.seq == 2 && it.context == thread },
        )
        val waiting = mode == AttentionMode.FOLLOW
        assertEquals(if (waiting) 1 else 2, state.value.view.revealed)
        assertEquals(
            waiting,
            state.value.view
                .items(thread)
                .isEmpty(),
        )
        assertNull(state.value.readThrough[next])
    }

    private fun enter(
        view: ComposeView,
        time: MediaSession,
        host: SessionPhoneHost<ChatRoute, String, Unit>,
    ) {
        val row = view.chatNodes().first { it.chatLabel() != null }
        assertTrue(row.chatLabel()?.contains("Arrival") == true)
        assertTrue(row.chatLabel()?.contains("1 unread") == true)
        assertTrue(row.config[SemanticsActions.OnClick].action?.invoke() == true)
        assertEquals(ChatRoute.Thread(next), routes.current.value)
        host.intent(Intent.Focus(OpContext.InThread(next)))
        time.advance(0L)
        assertEquals(2, time.director.state.value.view.revealed)
        view.layoutChat()
        assertEquals(setOf(2L), display.value)
        time.advance(299L)
        assertNull(time.director.state.value.readThrough[next])
        time.advance(1L)
        assertEquals(2, time.director.state.value.readThrough[next])
        assertNull(time.director.state.value.readThrough[first.id])
        assertEquals(2, time.director.state.value.view.revealed)
    }

    @Composable
    private fun visibleConversation(
        visit: VisitViewport,
        session: TitleSession,
    ) {
        val row =
            session.state.value.view
                .items(OpContext.InThread(next))
                .single() as Item.Bubble
        val shown = remember { mutableStateOf(emptySet<Long>()) }
        val key = setOf(row.seq.toLong())
        BasicText((row.body as Body.Text).text, Modifier.onGloballyPositioned { shown.value = key })
        observeVisitViewport(visit, ConversationFocus(next, false)) { shown.value }
    }

    private class Routes : PhoneNavigator<ChatRoute, String> {
        val current = mutableStateOf<ChatRoute>(ChatRoute.List)

        override fun push(route: ChatRoute) {
            current.value = route
        }

        override fun back() {
            current.value = ChatRoute.List
        }

        override fun open(
            app: AppId,
            route: ChatRoute,
        ) = error("Unexpected app switch")

        override fun home() = error("Unexpected home")

        override fun showSurface(request: String) = error("Unexpected surface")
    }
}
