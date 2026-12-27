package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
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
import kotlin.test.assertNotNull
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
                val notices = session.state.value.director.notices
                host.intent(Intent.Unlock(notices.single()))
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
                val notices = session.state.value.director.notices
                host.intent(Intent.Unlock(notices.single()))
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
    fun theArgumentMenuOffersOneRevealedMessageOrItsConversationWithoutAStoryCommit() = argumentMenu(paused = false)

    @Test
    fun retainedUseCannotSelectAConversationAfterResumeOrWhenTheMenuReopens() = argumentMenu(paused = true)

    private fun argumentMenu(paused: Boolean) =
        playing().use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(0L)
            SessionPhoneHost(session, title, routes, Unit) {}.use { host ->
                val notices = session.state.value.director.notices
                host.intent(Intent.Unlock(notices.single()))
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
                    if (paused) view.checkResumedMenu(label, links) else assertTrue(view.openArgumentMenu(label)())
                    assertEquals(listOf<Target>(Target.Thread(chat.id)), links.conversations.toList())
                    assertTrue(links.messages.isEmpty())
                    assertEquals(AppRoute(chat.host), routes.current.value)
                    if (paused) return@withConversation
                    view.selectMessage(label, host.lex.text(LexKeys.LIVE_MENU_USE))
                    assertEquals(listOf(chat.id to row.seq), links.messages.toList())
                    assertEquals(1, links.conversations.size)
                }
                time.advanceUntilIdle()
                val after = session.state.value
                assertEquals(frame.committedInputs, after.committedInputs)
                assertTrue(after.lastRejection == null)
                if (paused) {
                    assertEquals(frame.viewState, after.viewState)
                    assertEquals(frame.readThrough, after.readThrough)
                }
            }
        }

    private fun ComposeView.selectMessage(
        label: String,
        unavailable: String,
    ) {
        routes.push(AppRoute(chat.host, chat.id))
        layoutChat()
        val driver = SemanticDriver(this)
        driver.hold("Earlier")
        layoutChat()
        assertFalse(unavailable in labels())
        driver.tap(label)
    }

    private fun ComposeView.checkResumedMenu(
        label: String,
        links: ArgumentSelection,
    ) {
        val use = openArgumentMenu(label)
        pauseAndResumeChat()
        assertFalse(use())
        settleChat(36)
        assertTrue(popupNodes(this).isEmpty())
        assertTrue(links.conversations.isEmpty())
        val fresh = openArgumentMenu(label)
        assertFalse(use())
        assertTrue(links.conversations.isEmpty())
        assertTrue(fresh())
        assertFalse(fresh())
    }

    private fun ComposeView.openArgumentMenu(label: String): () -> Boolean {
        SemanticDriver(this).hold("Earlier")
        layoutChat()
        val item =
            popupNodes(this).single { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true
            }
        return assertNotNull(item.config[SemanticsActions.OnClick].action)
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
