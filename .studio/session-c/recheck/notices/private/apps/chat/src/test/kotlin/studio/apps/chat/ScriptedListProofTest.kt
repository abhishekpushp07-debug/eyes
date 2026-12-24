package studio.apps.chat

import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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
import studio.apps.chat.live.VisitRows
import studio.apps.chat.live.VisitViewport
import studio.apps.chat.live.observeVisitViewport
import studio.apps.chat.thread.ReadTracking
import studio.engine.ListJournal
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.AttentionMode
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.PacingProfile
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import studio.ui.phone.ListPhone
import studio.ui.phone.notify.trackReadExposure
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Script keys, step counts and exact dwell thresholds.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ScriptedListProofTest {
    private val base = ArtworkEpisode()
    private val original = base.titlePack
    private val first = original.cast.threads.single()
    private val rows = List(19) { i ->
        ThreadDef(
            ThreadId("row-$i"), "Entry $i", ThreadKind.CHAT, "Entry $i",
            first.host, first.members, preexisting = i != 18,
        )
    }
    private val target = rows[13].id
    private val shade = rows[9].id
    private val fresh = rows.last().id
    private val contacts = original.cast.contacts
    private val cast = Cast(contacts, rows)
    private val manifest = original.manifest.run {
        TitleManifest(
            id, name, version, engineApi, seasons = seasons,
            attention = AttentionMode.FREE,
            pacing = PacingProfile(minTypingMs = 1400L, maxTypingMs = 1550L),
        )
    }
    private val title = original.copy(cast = cast, manifest = manifest)
    private val plugin = ChatPlugin.fromManifest(first.host, ChatKind.CHAT, rows)
    private val style = SessionListStyle(sampleStyle(), Color.Blue, ListMotion(true, snap(), snap()))
    private val scroll = LazyListState()
    private val showShade = mutableStateOf(false)
    private var anchor: Long? = null

    @Test
    fun compiledMiniRetainsExtendedKindsAndRejectsForeignRoutes() {
        val defs = ListJournal.mini().cast.threads
        val chatKinds = setOf(ThreadKind.CHAT, ThreadKind.GROUP, ThreadKind.ARCHIVE)
        val messageKinds = setOf(ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER)
        assertEquals(6, defs.size)
        assertTrue(defs.map { it.kind }.toSet() == ThreadKind.entries.toSet())
        val core = defs.filter { it.kind == ThreadKind.CHAT || it.kind == ThreadKind.GROUP || it.kind == ThreadKind.SMS }
        for (definitions in listOf(core, defs)) {
            val chat = ChatPlugin.fromManifest(AppId("chat"), ChatKind.CHAT, definitions)
            val messages = ChatPlugin.fromManifest(AppId("messages"), ChatKind.MESSAGES, definitions)
            assertTrue(chat.threads == definitions.filter { it.kind in chatKinds }.map { it.id }.toSet())
            assertTrue(messages.threads == definitions.filter { it.kind in messageKinds }.map { it.id }.toSet())
            definitions.forEach { def ->
                val route = ChatRoute.Thread(def.id)
                assertTrue(chat.route(route) == if (def.kind in chatKinds) route else ChatRoute.List)
                assertTrue(messages.route(route) == if (def.kind in messageKinds) route else ChatRoute.List)
            }
        }
    }

    private fun playing(): MediaSession {
        val sender = contacts.single { it.kind == ContactKind.PERSON }.id
        val player = contacts.single { it.kind == ContactKind.ME }.id
        val ops = listOf(
            Op.Enter(OpContext.InThread(rows.first().id)),
            Op.Say(sender, Body.Text("Earlier"), StoryInstant(60L)),
            Op.Enter(OpContext.InThread(target)),
            Op.Say(sender, Body.Text("Arrival"), StoryInstant(61L)),
            Op.Enter(OpContext.InThread(fresh)),
            Op.Say(sender, Body.Text("New row"), StoryInstant(62L)),
            Op.Enter(OpContext.InThread(shade)),
            Op.Say(sender, Body.Text("Shade first"), StoryInstant(63L)),
            Op.Say(sender, Body.Text("Shade second"), StoryInstant(64L)),
            Op.Say(player, Body.Text("Continue")),
            Op.Lock("Done", true),
        )
        val episode = EpisodePack(base.pack.header, ops)
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    }

    @Test
    fun liveListShadeAndBackKeepOneJournalAndTheSameScrolledRow() =
        playing().use { time ->
            time.advance(0L)
            val session = time.director
            val links = ChatLinks(rows.associate { it.id to it.host }) { id ->
                session.state.value.view.items(OpContext.InThread(id)).map { it.seq.toLong() }
            }
            ListPhone<ChatRoute>(session, title, time.clock, time.scope).use { phone ->
                phone.host.intent(Intent.Unlock())
                time.advance(0L)
                withConversation(content = {
                    phone.bind { it.threadOrNull() }
                    Box {
                        when (val route = phone.current) {
                            ChatRoute.List -> plugin.sessionThreadList(phone.host, scroll, style)
                            is ChatRoute.Thread -> thread(route, time)
                            else -> Unit
                        }
                        if (showShade.value) {
                            phone.shade {
                                links.open(phone.host.nav, it)
                                showShade.value = false
                            }
                        }
                    }
                }) { view ->
                    phone.host.nav.open(first.host, ChatRoute.List)
                    view.flush(time)
                    assertEquals(ChatRoute.List, phone.current)
                    raisedAndRead(view, time, phone)
                    insertedOffscreen(view, time)
                    shadeAndBack(view, time, phone)
                }
            }
        }

    private fun ComposeView.flush(time: MediaSession) {
        layoutChat()
        time.advance(0L)
        layoutChat()
        assertEquals(0, ListJournal.length(time.director))
    }

    private fun ComposeView.reach(time: MediaSession, count: Int) {
        val deadline = time.nowMs + 8_000L
        while (time.director.state.value.view.revealed < count && time.nowMs < deadline) time.advance(20L)
        assertEquals(count, time.director.state.value.view.revealed)
        flush(time)
    }

    private fun raisedAndRead(view: ComposeView, time: MediaSession, phone: ListPhone<ChatRoute>) {
        view.reach(time, 1)
        assertTrue(view.chatNodes().mapNotNull { it.chatLabel() }.first().contains("Earlier"))
        assertEquals(18, scroll.layoutInfo.totalItemsCount)
        assertEquals(0, phone.unread(target))
        view.reach(time, 2)
        val raised = view.chatNodes().first { it.chatLabel() != null }
        assertTrue(raised.chatLabel()?.contains("Arrival") == true)
        assertTrue(raised.chatLabel()?.contains("1 unread") == true)
        assertEquals(1, phone.unread(target))
        assertTrue(raised.config[SemanticsActions.OnClick].action?.invoke() == true)
        view.flush(time)
        assertEquals(ChatRoute.Thread(target), phone.current)
        assertEquals(OpContext.InThread(target), time.director.state.value.director.focus)
        assertEquals(2L, anchor)
        time.advance(299L)
        assertNull(time.director.state.value.readThrough[target])
        assertEquals(1, phone.unread(target))
        time.advance(1L)
        assertEquals(2, time.director.state.value.readThrough[target])
        assertEquals(0, phone.unread(target))
        assertEquals(1, phone.unread(rows.first().id))
        phone.host.nav.back()
        view.flush(time)
        val label = view.chatNodes().mapNotNull { it.chatLabel() }.first()
        assertTrue("Arrival" in label && "unread" !in label)
    }

    private fun start() = scroll.layoutInfo.visibleItemsInfo.first().key to scroll.firstVisibleItemScrollOffset

    private fun insertedOffscreen(view: ComposeView, time: MediaSession) {
        scroll.requestScrollToItem(5, 8)
        view.flush(time)
        val prior = start()
        assertEquals(8, prior.second)
        view.reach(time, 3)
        assertEquals(19, scroll.layoutInfo.totalItemsCount)
        assertEquals(prior, start())
    }

    private fun shadeAndBack(view: ComposeView, time: MediaSession, phone: ListPhone<ChatRoute>) {
        view.reach(time, 4)
        view.reach(time, 5)
        val prior = start()
        assertEquals(2, phone.unread(shade))
        showShade.value = true
        view.flush(time)
        val tap = view.chatNodes().first {
            it.config.getOrNull(SemanticsProperties.Text)?.any { word -> word.text == "open-" + shade.value } == true &&
                it.config.getOrNull(SemanticsActions.OnClick) != null
        }
        assertTrue(tap.config[SemanticsActions.OnClick].action?.invoke() == true)
        view.flush(time)
        assertEquals(first.host, phone.activeApp)
        assertEquals(ChatRoute.Thread(shade), phone.current)
        assertEquals(4L, anchor)
        assertEquals(OpContext.InThread(shade), time.director.state.value.director.focus)
        assertTrue(view.chatNodes().any { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text == "Shade first" } == true })
        phone.host.nav.back()
        view.flush(time)
        assertEquals(ChatRoute.List, phone.current)
        assertEquals(prior, start())
        phone.host.nav.back()
        view.flush(time)
        assertNull(phone.current)
        assertNull(phone.activeApp)
    }

    @Composable
    private fun thread(route: ChatRoute.Thread, time: MediaSession) {
        val id = route.threadId
        val session = time.director
        val frame = remember(route) { session.state.value }
        val visible = frame.view.items(OpContext.InThread(id)).filterIsInstance<Item.Bubble>()
        val keys = visible.map { it.seq.toLong() }
        val display = remember(route) { MutableStateFlow(emptySet<Long>()) }
        val tracking = remember(route) {
            val unread = keys.filter { it > (frame.readThrough[id] ?: 0) }.toSet()
            ReadTracking(id, keys, unread, route.at, false)
        }
        val visit = remember(route) {
            VisitViewport(id, tracking, { time.nowMs }) { _, seen, _ -> display.value = seen }
        }
        val list = rememberLazyListState(keys.indexOf(tracking.anchor?.seq).coerceAtLeast(0))
        DisposableEffect(visit) {
            val job = time.scope.launch { session.trackReadExposure(id, frame.playback, time.clock, display) }
            onDispose { job.cancel() }
        }
        LazyColumn(state = list) {
            items(visible.size) { index -> BasicText((visible[index].body as Body.Text).text) }
        }
        observeVisitViewport(visit, ConversationFocus(id, false, 0f)) {
            VisitRows(list.layoutInfo.visibleItemsInfo.map { keys[it.index] }.toSet(), keys.toSet())
        }
        SideEffect { anchor = tracking.anchor?.seq }
    }
}
