package studio.apps.chat

import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.ArgumentOffers
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class InstalledChatPluginTest {
    private val fixture = ArtworkEpisode()
    private val title = fixture.titlePack
    private val chat = title.cast.threads.single()
    private val plugins = ChatPlugins.forTitle(title)
    private val plugin = plugins.single { it.kind == "chat" }
    private val routes = Routes(AppRoute(chat.host))

    private fun playing(): MediaSession {
        val peer = title.cast.contacts.single { it.kind == ContactKind.PERSON }
        val player = title.cast.contacts.single { it.kind == ContactKind.ME }
        val script =
            listOf(
                Op.Enter(OpContext.InThread(chat.id)),
                Op.Say(peer.id, Body.Text("Earlier"), StoryInstant(60L)),
                Op.Say(player.id, Body.Text("Continue")),
                Op.Say(peer.id, Body.Text("Unrevealed")),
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
    fun chatsUseTheKitSpeechBubbleOnTheHomeScreen() {
        assertSame(Icons.ChatBubble, plugin.defaultIcon)
    }

    @Test
    fun aWaitingNoticeCountsOnTheHostBeforeItsFirstBubbleIsRevealed() =
        playing().use { time ->
            time.director.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(0L)
            val state = time.director.state.value
            assertEquals(0, state.view.revealed)
            assertEquals(1, state.director.notices.size)
            assertEquals(1, plugin.badge(state))
            assertEquals(0, plugins.single { it.kind == "messages" }.badge(state))
        }

    @Test
    fun registryRoutesThroughTheShellAndKeepsFutureRowsHidden() =
        playing().use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(0L)
            SessionPhoneHost(session, title, routes, Unit) {}.use { host ->
                host.intent(
                    Intent.Unlock(
                        session.state.value.director.notices
                            .single(),
                    ),
                )
                time.advanceUntilIdle()
                assertEquals(1, plugin.badge(session.state.value))
                assertEquals(0, plugins.single { it.kind == "messages" }.badge(session.state.value))
                withConversation(content = {
                    StudioTheme(reduceMotion = true) { plugin.Screen(routes.current.value, host) }
                }) { view ->
                    val row = view.chatNodes().first { it.chatLabel()?.contains("Earlier") == true }
                    assertTrue(row.config[SemanticsActions.OnClick].action?.invoke() == true)
                    assertEquals(AppRoute(chat.host, chat.id), routes.current.value)
                    view.layoutChat()
                    assertTrue(view.labels().any { it.contains("Earlier") })
                    assertFalse(view.labels().any { it.contains("Unrevealed") })
                    inspectContact(view)
                    inspectMessage(view)
                    host.nav.back()
                    view.layoutChat()
                    assertTrue(view.chatNodes().any { it.chatLabel()?.contains("1 unread") == true })
                }
            }
        }

    @Test
    fun departingChatDoesNotClearTheShellsFilesFocus() =
        playing().use { time ->
            val session = time.director
            time.advanceUntilIdle()
            val files = OpContext.InApp(AppId("files"))
            SessionPhoneHost(session, title, routes, Unit) {}.use { host ->
                host.intent(
                    Intent.Unlock(
                        session.state.value.director.notices
                            .single(),
                    ),
                )
                time.advanceUntilIdle()
                routes.push(AppRoute(chat.host, chat.id))
                withConversation(content = {
                    val page = routes.current.value
                    if (page.app == chat.host) StudioTheme(reduceMotion = true) { plugin.Screen(page, host) }
                }) { view ->
                    assertTrue(view.labels().any { it.contains("Earlier") })
                    // The shell can report the next route before its outgoing layer detaches.
                    host.intent(Intent.Focus(files))
                    time.advanceUntilIdle()
                    assertEquals(files, session.state.value.director.focus)
                    routes.push(AppRoute(files.id))
                    view.settleChat()
                    time.advanceUntilIdle()
                    assertEquals(files, session.state.value.director.focus)
                }
            }
        }

    @Test
    fun theArgumentMenuOffersOneRevealedMessageOrItsConversationWithoutAStoryCommit() =
        playing().use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(0L)
            SessionPhoneHost(session, title, routes, Unit) {}.use { host ->
                val notice =
                    session.state.value.director.notices
                        .single()
                host.intent(Intent.Unlock(notice))
                time.advanceUntilIdle()
                val frame = session.state.value
                val row = frame.view.items(OpContext.InThread(chat.id)).single()
                val links = ArgumentSelection()
                val label = host.lex.text(LexKeys.ARGUMENT_USE)
                withConversation(content = {
                    CompositionLocalProvider(LocalArgumentLinks provides links) {
                        StudioTheme(reduceMotion = true) { plugin.Screen(routes.current.value, host) }
                    }
                }) { view ->
                    val driver = SemanticDriver(view)
                    openArgumentMenu(view, driver, label)
                    assertEquals(listOf<Target>(Target.Thread(chat.id)), links.conversations.toList())
                    assertTrue(links.messages.isEmpty())
                    routes.push(AppRoute(chat.host, chat.id))
                    view.layoutChat()
                    driver.hold("Earlier")
                    view.layoutChat()
                    assertFalse(host.lex.text(LexKeys.LIVE_MENU_USE) in view.labels())
                    driver.tap(label)
                    assertEquals(listOf(chat.id to row.seq), links.messages.toList())
                    assertEquals(1, links.conversations.size)
                }
                time.advanceUntilIdle()
                assertEquals(frame.committedInputs, session.state.value.committedInputs)
                assertTrue(session.state.value.lastRejection == null)
            }
        }

    private fun openArgumentMenu(
        view: ComposeView,
        driver: SemanticDriver,
        label: String,
    ) {
        driver.hold("Earlier")
        view.layoutChat()
        pressPopup(label)
    }

    private class ArgumentSelection : ArgumentOffers {
        val conversations = mutableListOf<Target>()
        val messages = mutableListOf<Pair<ThreadId, Int>>()

        override fun offer(target: Target): () -> Boolean = { conversations.add(target) }

        override fun message(
            thread: ThreadId,
            seq: Int,
        ): () -> Boolean = { messages.add(thread to seq) }
    }

    /** Compose popups live in their own Android window, outside the list's semantics tree. */
    private fun pressPopup(label: String) {
        val actions =
            WindowInspector.getGlobalWindowViews().filterIsInstance<ViewGroup>().flatMap { window ->
                val root = window.getChildAt(0) as? RootForTest ?: return@flatMap emptyList()
                root.measureAndLayoutForTest()
                root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true).mapNotNull { node ->
                    val text = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                    if (text.none { it.text == label }) return@mapNotNull null
                    node.config.getOrNull(SemanticsActions.OnClick)?.action
                }
            }
        assertTrue(actions.single().invoke())
    }

    private fun inspectContact(view: ComposeView) {
        val header =
            view.chatNodes().first {
                it.config.contains(SemanticsProperties.Heading) && it.config.contains(SemanticsActions.OnClick)
            }
        assertTrue(header.config[SemanticsActions.OnClick].action?.invoke() == true)
        view.layoutChat()
        assertTrue(view.chatTexts().any { it.startsWith("Shared media") })
        val dismiss = view.chatNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.Dismiss) }
        assertTrue(dismiss.action?.invoke() == true)
        view.layoutChat()
    }

    private fun inspectMessage(view: ComposeView) {
        val press = view.chatNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.OnLongClick) }
        assertTrue(press.action?.invoke() == true)
        view.layoutChat()
        val labels = view.chatTexts()
        assertTrue(labels.any { it.startsWith("Save as") })
        assertFalse(labels.any { it.contains("Use as answer") })
        SemanticDriver(view).tap("Message info")
        view.layoutChat()
        assertTrue(view.chatTexts().any { it.startsWith("Sent ") })
    }

    private fun ComposeView.labels() = chatNodes().mapNotNull { it.chatLabel() } + chatTexts()

    private class Routes(
        private val start: AppRoute,
    ) : PhoneNavigator<AppRoute, SurfaceRequest> {
        val current = mutableStateOf(start)

        override fun push(route: AppRoute) {
            current.value = route
        }

        override fun back() {
            current.value = start
        }

        override fun open(
            app: AppId,
            route: AppRoute,
        ) = error("Unexpected app switch")

        override fun home() = error("Unexpected home")

        override fun showSurface(request: SurfaceRequest) = error("Unexpected surface")
    }
}
