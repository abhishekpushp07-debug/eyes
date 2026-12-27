package studio.ui.phone

import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.ScrollAnchor
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.kit.icons.Icons
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.HistoryPlace
import studio.ui.phone.shell.LocalHistoryPlace
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneSession
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.SessionNavigation
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.StoryPhone
import studio.ui.phone.shell.bindNavigation
import studio.ui.phone.shell.onThreadDeparture
import studio.ui.phone.shell.route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ThreadDepartureTest {
    @Test
    fun recomposingWhileUnfocusedKeepsTheDepartureLatchedUntilReturn() {
        val place = HistoryPlace()
        val offset = mutableIntStateOf(PAUSE)
        val saves = mutableListOf<Int>()
        withShell({
            CompositionLocalProvider(LocalHistoryPlace provides place) {
                val measured = offset.intValue
                onThreadDeparture(chat.id) { saves.add(measured) }
            }
        }) { view ->
            checkNotNull(place.beforeFocus)(null)
            offset.intValue = NOTICE
            view.settleShell()
            checkNotNull(place.beforeFocus)(null)
            assertEquals(listOf(PAUSE), saves)
            checkNotNull(place.beforeFocus)(chat.id)
            checkNotNull(place.beforeFocus)(group.id)
            assertEquals(listOf(PAUSE, NOTICE), saves)
        }
    }

    @Test
    fun backBeforeTheNextFrameLetsTheReturnedChatSaveItsNewOffset() {
        val row = Op.Say(sender, Body.Text("Incoming"))
        val script = NoticeProgram(listOf(Op.Enter(chat), row, row, Op.Enter(group), row), follow = true)
        script.session().use { time ->
            val (first, _) = time.restoreChat()
            val owner = time.director
            val run = owner.state.value.playback
            val phone = ShellController(PhoneUiState<AppRoute>(locked = false), {}, {}) { owner.intent(it.route(run)) }
            phone.thread = { _, route -> route.thread }
            phone.dispatch(PhoneAction.OpenApp(app, AppRoute(app, chat.id)))
            val nav = SessionNavigation(phone, owner) { null }
            var offset = PAUSE
            val saves = mutableListOf<Int>()
            withShellActivity({
                bindNavigation(PhoneSession(owner), phone, nav, phone.thread) { OPEN }
                CompositionLocalProvider(LocalHistoryPlace provides phone.history) {
                    onThreadDeparture(chat.id) {
                        saves.add(offset)
                        owner.intent(Intent.Scroll(chat.id, ScrollAnchor(first, offset), run, HEIGHT))
                    }
                }
            }) { activity, view ->
                time.advance(NOW)
                assertEquals(chat, owner.state.value.director.focus)
                phone.roundTripsWhilePaused(activity, view, saves)
                time.advance(NOW)
                phone.roundTrip(AppRoute(app, chat.id, first.toLong()))
                assertEquals(listOf(PAUSE), saves)
                offset = NOTICE
                phone.roundTrip(AppRoute(app, group.id))
                assertEquals(listOf(PAUSE, NOTICE), saves)
                offset = BACK
                phone.back()
                assertEquals(listOf(PAUSE, NOTICE, BACK), saves)
                time.advance(NOW)
                assertNull(owner.state.value.viewState.openThread)
                assertEquals(ScrollAnchor(first, BACK), owner.state.value.viewState.scroll[chat.id])
            }
        }
    }

    private fun ShellController<AppRoute>.roundTrip(route: AppRoute) {
        dispatch(PhoneAction.Push(route))
        back()
    }

    private fun ShellController<AppRoute>.roundTripsWhilePaused(
        activity: ActivityController<ComponentActivity>,
        view: ComposeView,
        saves: List<Int>,
    ) {
        activity.pause()
        view.settleShell()
        assertEquals(listOf(PAUSE), saves)
        val other = AppRoute(app, group.id)
        roundTrip(other)
        roundTrip(other)
        assertEquals(listOf(PAUSE), saves)
        activity.resume()
        view.settleShell()
    }

    @Test
    fun focusLossNoticeAndSystemBackSaveWhileTheDepartingChatIsStillCurrent() {
        val firstDelivery = Op.Say(sender, Body.Text("Incoming"))
        val start = listOf(Op.Enter(chat), firstDelivery, firstDelivery)
        val switch = listOf(Op.Enter(group), firstDelivery, Op.Enter(chat), firstDelivery)
        val script = NoticeProgram(start + switch + switch, follow = true)
        script.session().use { time ->
            val owner = time.director
            val (first, unread) = time.restoreChat()
            val reader = Reader { owner.state.value }
            val plugins = Plugins(listOf(reader), listOf(Fallback))
            val installed = PhoneInstallation(owner, script.title, plugins, time.clock) { Services }
            withShellActivity({
                StudioTheme(reduceMotion = true) { StoryPhone(installed, { null }, {}, {}) }
            }) { activity, view ->
                assertEquals(AppRoute(app, chat.id), reader.current)
                time.pauseAndResume(activity, view, first)
                reader.offset = NOTICE
                view.openNotice("Work")
                time.advanceUntilIdle()
                assertEquals(group, owner.state.value.director.focus)
                assertEquals(AppRoute(app, group.id, openedFromNotice = true), reader.current)
                assertEquals(ScrollAnchor(first, NOTICE), owner.state.value.viewState.scroll[chat.id])
                view.openNotice("Jo Carter")
                time.advanceUntilIdle()
                view.settleShell()
                reader.jumpAndReturn(view, first)
                assertEquals(AppRoute(app, chat.id, unread.toLong()), reader.current)
                reader.offset = BACK
                activity.get().onBackPressedDispatcher.onBackPressed()
                view.settleShell()
                time.advance(NOW)
                val saved = owner.state.value.viewState
                assertNull(saved.openThread)
                assertEquals(ScrollAnchor(first, BACK), saved.scroll[chat.id])
                assertEquals(first, saved.readThrough[chat.id])
                assertEquals(listOf(chat.id, chat.id, group.id, chat.id), reader.departures)
            }
        }
    }

    private fun VirtualDirector<TitleSession, SessionState>.restoreChat(): Pair<Int, Int> {
        director.intent(Intent.View(ViewState(route = "app/" + app.value, openThread = chat.id)))
        advanceUntilIdle()
        val locked = director.state.value
        director.intent(Intent.Unlock(locked.director.notices.single()))
        advanceUntilIdle()
        val rows =
            director.state.value.view
                .items(chat)
        val first = rows.first().seq
        val unread = rows.last().seq
        assertTrue(first < unread)
        director.intent(Intent.View(chat.id, first, locked.playback))
        advance(NOW)
        return first to unread
    }

    private fun VirtualDirector<TitleSession, SessionState>.pauseAndResume(
        activity: ActivityController<ComponentActivity>,
        view: ComposeView,
        first: Int,
    ) {
        activity.pause()
        view.settleShell()
        advance(NOW)
        assertNull(director.state.value.director.focus)
        assertEquals(ScrollAnchor(first, PAUSE), director.state.value.viewState.scroll[chat.id])
        activity.resume()
        view.settleShell()
        advance(NOW)
        assertEquals(chat, director.state.value.director.focus)
    }

    private fun ComposeView.openNotice(sender: String) {
        val row = awaitNoticeFrom(sender)
        assertTrue(!row.boundsInRoot.isEmpty)
        assertTrue(row.config[SemanticsActions.OnClick].action?.invoke() == true)
        settleShell()
    }

    private class Reader(
        private val frame: () -> SessionState,
    ) : AppPlugin {
        override val kind = "chat"
        override val defaultIcon get() = Icons.Phone
        override val labelKey = "inbox"

        override fun badge(state: SessionState): Int = state.director.notices.size

        var offset = PAUSE
        var current: AppRoute? = null
        val departures = mutableListOf<ThreadId>()
        private lateinit var mounted: AppPluginHost

        fun jumpAndReturn(
            view: ComposeView,
            first: Int,
        ) {
            val jump = AppRoute(app, chat.id, first.toLong())
            mounted.nav.push(jump)
            view.settleShell()
            assertEquals(jump, current)
            mounted.nav.back()
            view.settleShell()
        }

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            BasicText(route.thread?.value ?: "Inbox")
            SideEffect {
                current = route
                mounted = host
            }
            val thread = route.thread ?: return
            onThreadDeparture(thread) {
                departures.add(thread)
                val state = frame()
                val first =
                    state.view
                        .items(OpContext.InThread(thread))
                        .first()
                        .seq
                host.intent(Intent.Scroll(thread, ScrollAnchor(first, offset), state.playback, HEIGHT))
            }
        }
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private object Fallback : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private companion object {
        const val OPEN = 1f
        const val NOW = 0L
        const val PAUSE = 7
        const val NOTICE = 13
        const val BACK = 21
        const val HEIGHT = 40
    }
}
