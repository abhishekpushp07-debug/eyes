package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ListMotion
import studio.apps.chat.list.SessionListStyle
import studio.apps.chat.list.sessionThreadList
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.testkit.VirtualDirector
import studio.ui.kit.tokens.MotionTokens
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
                    assertTrue(
                        time.director.state.value.readThrough
                            .isEmpty(),
                    )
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
                withConversation(content = {
                    if (listed.value) chat.sessionThreadList(host, scroll, style)
                }) { view ->
                    scroll.requestScrollToItem(5, 8)
                    view.layoutChat()
                    val before = firstRowKey()
                    assertEquals(8, scroll.firstVisibleItemScrollOffset)
                    listed.value = false
                    view.layoutChat()
                    listed.value = true
                    view.layoutChat()
                    assertEquals(before, firstRowKey())
                    assertEquals(8, scroll.firstVisibleItemScrollOffset)
                }
            }
        }
    }

    private fun firstRowKey(): Any {
        val visible = scroll.layoutInfo.visibleItemsInfo
        return visible.first().key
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
}
