package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.animation.core.snap
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ListMotion
import studio.apps.chat.list.SessionListStyle
import studio.apps.chat.list.sessionThreadList
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PhoneNavigator
import kotlin.test.Test
import kotlin.test.assertEquals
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
    private val style = SessionListStyle(sampleStyle(), Color.Blue, ListMotion(true, snap(), snap()))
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
