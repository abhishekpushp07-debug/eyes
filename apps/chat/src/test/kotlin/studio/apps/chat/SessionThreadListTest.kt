package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ListMotion
import studio.apps.chat.list.SessionListStyle
import studio.apps.chat.list.sessionThreadList
import studio.apps.evidence.drop.EvidenceDockTab
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.plugin.EvidenceAnchors
import studio.ui.phone.plugin.LocalEvidenceAnchors
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SessionThreadListTest {
    private val fixture = MediaSessionFixture()
    private val plugin =
        ChatPlugin.fromManifest(
            fixture.cast.threads
                .single()
                .host,
            ChatKind.CHAT,
            fixture.cast.threads,
        )
    private val scroll = LazyListState()
    private val style = SessionListStyle(sampleStyle(), Color.Blue, ListMotion(MotionTokens.Reduced, Color.White))
    private val actions = Routes()

    @Test
    fun installedDockClearsUnreadCountAndBothControlsOpenIndependently() =
        fixture.playing().use { time ->
            fixture.unlock(time)
            val anchors = EvidenceAnchors()
            var opened = false
            SessionPhoneHost(time.director, fixture.title, actions, Unit) {}.use { host ->
                withConversation(ChatViewport(height = ONE_LARGE_ROW, scale = LARGE_TEXT), {
                    StudioTheme {
                        CompositionLocalProvider(LocalEvidenceAnchors provides anchors) {
                            Box(Modifier.fillMaxSize()) {
                                plugin.sessionThreadList(host, scroll, style)
                                Box(Modifier.align(Alignment.CenterEnd).then(anchors.dockAnchor())) {
                                    EvidenceDockTab(PIN_COUNT, true, { opened = true })
                                }
                            }
                        }
                    }
                }) { view ->
                    val buttons = view.chatNodes().filter { SemanticsActions.OnClick in it.config }
                    val row = buttons.single { it.chatLabel()?.contains("Blue sky") == true }
                    val dock = buttons.single { it !== row }
                    val unread =
                        view.mediaNodes().single { node ->
                            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "1" } == true
                        }
                    assertEquals(view.width, row.size.width)
                    assertEquals(dock.size.width, anchors.dockWidthPx)
                    assertTrue(unread.boundsInRoot.right <= dock.boundsInRoot.left)
                    TimelineFinger(view, dock.boundsInRoot.center).lift()
                    assertTrue(opened)
                    assertTrue(actions.routes.isEmpty())
                    TimelineFinger(view, unread.boundsInRoot.center).lift()
                    assertEquals(listOf<ChatRoute>(ChatRoute.Thread(fixture.thread)), actions.routes)
                }
            }
        }

    @Test
    fun onlyRevealedPreviewsAppearAndTheSelectedThreadStaysInsideItsApp() =
        fixture.playing().use { time ->
            fixture.unlock(time)
            val menu = mutableListOf<ThreadId>()
            SessionPhoneHost(time.director, fixture.title, actions, Unit) {}.use { host ->
                withConversation(content = { plugin.sessionThreadList(host, scroll, style, menu::add) }) { view ->
                    val first = view.chatNodes().single { it.chatLabel()?.contains("Blue sky") == true }
                    assertTrue(view.chatNodes().none { it.chatLabel()?.contains("New photo") == true })
                    assertTrue(first.config[SemanticsActions.OnLongClick].action?.invoke() == true)
                    assertEquals(listOf(fixture.thread), menu)
                    assertTrue(first.config[SemanticsActions.OnClick].action?.invoke() == true)
                    assertEquals(listOf<ChatRoute>(ChatRoute.Thread(fixture.thread)), actions.routes)
                    val reads = time.director.state.value.readThrough
                    assertTrue(reads.isEmpty())
                    checkResume(view, time, host)
                }
            }
        }

    @Test
    fun rowActionsRequireAnActiveListPublication() =
        fixture.playing().use { time ->
            fixture.unlock(time)
            val menu = mutableListOf<ThreadId>()
            val listed = mutableStateOf(true)
            SessionPhoneHost(time.director, fixture.title, actions, Unit) {}.use { host ->
                withConversation(content = {
                    if (listed.value) plugin.sessionThreadList(host, scroll, style, menu::add)
                }) { view ->
                    val lifecycle = (view.context as ComponentActivity).lifecycle as LifecycleRegistry
                    val row = view.chatNodes().single { it.chatLabel()?.contains("Blue sky") == true }
                    val tap = checkNotNull(row.config[SemanticsActions.OnClick].action)
                    val hold = checkNotNull(row.config[SemanticsActions.OnLongClick].action)
                    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                    view.settleChat()
                    assertFalse(hold())
                    assertFalse(tap())
                    assertTrue(menu.isEmpty())
                    assertTrue(actions.routes.isEmpty())
                    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
                    view.settleChat()
                    assertTrue(hold())
                    assertTrue(tap())
                    assertEquals(listOf(fixture.thread), menu)
                    assertEquals(listOf<ChatRoute>(ChatRoute.Thread(fixture.thread)), actions.routes)
                    listed.value = false
                    view.layoutChat()
                    assertFalse(hold())
                    assertFalse(tap())
                    assertEquals(listOf(fixture.thread), menu)
                    assertEquals(listOf<ChatRoute>(ChatRoute.Thread(fixture.thread)), actions.routes)
                }
            }
        }

    private fun checkResume(
        view: ComposeView,
        time: MediaSession,
        host: SessionPhoneHost<ChatRoute, String, Unit>,
    ) {
        val lifecycle = (view.context as ComponentActivity).lifecycle as LifecycleRegistry
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        view.settleChat()
        host.intent(Intent.Play(Input.Send))
        time.advanceUntilIdle()
        view.settleChat()
        assertTrue(view.chatNodes().any { it.chatLabel()?.contains("Blue sky") == true })
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        view.settleChat()
        assertTrue(view.chatNodes().any { it.chatLabel()?.contains("New photo") == true })
    }

    @Test
    fun replacingTheHostDropsThePreviousPublicationAndDisablesItsNavigation() =
        fixture.playing().use { first ->
            fixture.playing().use { second ->
                fixture.unlock(first)
                second.advanceUntilIdle()
                val opened = SessionPhoneHost(first.director, fixture.title, actions, Unit) {}
                val locked = SessionPhoneHost(second.director, fixture.title, actions, Unit) {}
                val current = mutableStateOf(opened)
                withConversation(content = { plugin.sessionThreadList(current.value, scroll, style) }) { view ->
                    val row = view.chatNodes().single { it.chatLabel()?.contains("Blue sky") == true }
                    val tap = checkNotNull(row.config[SemanticsActions.OnClick].action)
                    opened.close()
                    // Compose only accepts clicks on attached nodes. Close the writer first.
                    assertTrue(tap())
                    assertTrue(actions.routes.isEmpty())
                    current.value = locked
                    view.settleChat()
                    opened.nav.push(ChatRoute.Thread(fixture.thread))
                    assertTrue(actions.routes.isEmpty())
                    assertTrue(view.chatNodes().none { it.chatLabel()?.contains("Blue sky") == true })
                    fixture.unlock(second)
                    view.settleChat()
                    assertTrue(view.chatNodes().any { it.chatLabel()?.contains("Blue sky") == true })
                }
                locked.close()
            }
        }

    @Test
    @Suppress("MagicNumber") // The nonzero offset must survive leaving and remounting a long list.
    fun returningToTheListWaitsForItsFirstPublicationBeforeMeasuring() {
        val first = fixture.cast.threads.single()
        val extra =
            List(18) {
                ThreadDef(ThreadId("row-$it"), "Row $it", ThreadKind.CHAT, "Row $it", first.host, first.members, true)
            }
        val threads = extra + first
        val title = fixture.title.copy(cast = Cast(fixture.cast.contacts, threads))
        val chat = ChatPlugin.fromManifest(first.host, ChatKind.CHAT, threads)
        val playing: MediaSession =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, fixture.pack, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        playing.use { time ->
            fixture.unlock(time)
            SessionPhoneHost(time.director, title, actions, Unit) {}.use { host ->
                val listed = mutableStateOf(true)
                val menu = mutableListOf<ThreadId>()
                withConversation(content = {
                    if (listed.value) chat.sessionThreadList(host, scroll, style, menu::add)
                }) { view ->
                    view.checkReturn(time, menu) { listed.value = it }
                }
            }
        }
    }

    private fun ComposeView.checkReturn(
        time: MediaSession,
        menu: List<ThreadId>,
        show: (Boolean) -> Unit,
    ) {
        checkRowReentry(scroll, fixture.thread)
        val initial = listRows().first()
        val tap = checkNotNull(initial.config[SemanticsActions.OnClick].action)
        val hold = checkNotNull(initial.config[SemanticsActions.OnLongClick].action)
        val reads = time.director.state.value.readThrough
        scroll.requestScrollToItem(RETURN_INDEX, RETURN_OFFSET)
        layoutChat()
        val before = scroll.layoutInfo.visibleItemsInfo[START_INDEX].key
        assertTrue(scroll.layoutInfo.visibleItemsInfo.none { it.key == fixture.thread.value })
        assertFalse(hold())
        assertFalse(tap())
        assertTrue(menu.isEmpty() && actions.routes.isEmpty())
        assertEquals(reads, time.director.state.value.readThrough)
        assertEquals(RETURN_OFFSET, scroll.firstVisibleItemScrollOffset)
        show(false)
        layoutChat()
        show(true)
        layoutChat()
        assertEquals(before, scroll.layoutInfo.visibleItemsInfo[START_INDEX].key)
        assertEquals(RETURN_OFFSET, scroll.firstVisibleItemScrollOffset)
        scroll.requestScrollToItem(START_INDEX)
        layoutChat()
        assertFalse(hold())
        assertFalse(tap())
        val current = listRows().first()
        assertTrue(checkNotNull(current.config[SemanticsActions.OnLongClick].action)())
        assertTrue(checkNotNull(current.config[SemanticsActions.OnClick].action)())
        assertEquals(listOf(fixture.thread), menu)
        assertEquals(listOf<ChatRoute>(ChatRoute.Thread(fixture.thread)), actions.routes)
    }

    private class Routes : PhoneNavigator<ChatRoute, String> {
        val routes = mutableListOf<ChatRoute>()

        override fun push(route: ChatRoute) {
            routes.add(route)
        }

        override fun open(
            app: AppId,
            route: ChatRoute,
        ) = error("Unexpected app switch")

        override fun home() = error("Unexpected home")

        override fun back() = error("Unexpected back")

        override fun showSurface(request: String) = error("Unexpected surface")
    }

    private companion object {
        const val START_INDEX = 0
        const val RETURN_INDEX = 5
        const val RETURN_OFFSET = 8
        const val LARGE_TEXT = 2f
        const val ONE_LARGE_ROW = 100
        const val PIN_COUNT = 123
    }
}
