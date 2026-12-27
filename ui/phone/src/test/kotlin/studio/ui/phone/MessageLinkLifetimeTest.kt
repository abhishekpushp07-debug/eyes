package studio.ui.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.PlaceId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.kit.icons.Icons
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.InstalledSurfaces
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PluginRoutes
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.desktop
import studio.ui.phone.shell.mount
import studio.ui.phone.shell.rememberDesktop
import studio.ui.phone.shell.rememberPageAccess
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val APP_OPEN = 1f

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MessageLinkLifetimeTest {
    private val program = NoticeProgram(listOf(Op.Enter(chat), Op.Say(sender, Body.Text("A note"))), follow = false)
    private val inbox = Inbox()
    private val plugins = Plugins(listOf(inbox), listOf(Card))

    private fun VirtualDirector<TitleSession, SessionState>.unlock(): TitleSession {
        director.intent(Intent.SetPace(Pace.INSTANT))
        advanceUntilIdle()
        val notices = director.state.value.director.notices
        director.intent(Intent.Unlock(notices.single()))
        advanceUntilIdle()
        return director
    }

    @Test
    fun noticeRetiresListActionsEvenWhenBackPrecedesTheNextFrame() {
        program.session().use { time ->
            val owner = time.unlock()
            val phone = PhoneInstallation(owner, program.title, plugins, time.clock) { Services }
            val mount = phone.pages(time.scope).mount
            val controller = mount.controller
            val travel = Animatable(APP_OPEN)
            mount.host.use {
                withShell({
                    StudioTheme(reduceMotion = true) {
                        val desktop = rememberDesktop(phone, mount.host, controller)
                        val route = controller.state.current as PhoneRoute.App
                        desktop.desktop(route.route, { travel }) {}
                    }
                }) { view ->
                    val retained = checkNotNull(inbox.access)
                    val list = PhoneRoute.App(app, AppRoute(app))
                    val child = AppRoute(app, chat.id)
                    controller.checkRejectedMoves(retained)

                    mount.navigation.open(chat)
                    assertEquals(PhoneRoute.App(app, child), controller.state.current)
                    assertFalse(retained())
                    controller.back()
                    assertEquals(list, controller.state.current)
                    assertFalse(retained())
                    view.settleShell()
                    assertFalse(retained())
                    val fresh = checkNotNull(inbox.access)
                    assertTrue(fresh())
                    mount.host.nav.push(child)
                    assertEquals(PhoneRoute.App(app, child), controller.state.current)
                    assertFalse(fresh())
                }
            }
        }
    }

    private fun ShellController<AppRoute>.checkRejectedMoves(retained: () -> Boolean) {
        val list = PhoneRoute.App(app, AppRoute(app))
        dispatch(PhoneAction.OpenApp(app, list.route))
        assertTrue(retained())

        fun blocked(
            cover: PhoneAction<AppRoute>,
            uncover: PhoneAction<AppRoute>,
        ) {
            dispatch(cover)
            assertFalse(retained())
            openChild(list, AppRoute(app, chat.id))
            dispatch(PhoneAction.Push(AppRoute(app, chat.id)))
            dispatch(uncover)
            assertEquals(list, state.current)
            assertTrue(retained())
        }
        val modal = Overlay("busy", required = false, coversContext = false)
        blocked(PhoneAction.ShowOverlay(modal), PhoneAction.HideOverlay(modal.key))
        blocked(PhoneAction.Lock, PhoneAction.Unlock)
        blocked(PhoneAction.EnterScene(PlaceId("outside")), PhoneAction.LeaveScene)
    }

    @Test
    fun retiringTheOldMountKeepsTheReplacementUntilItsOwnDisposal() {
        program.session().use { time ->
            val owner = time.unlock()
            val messages =
                owner.state.value.view
                    .items(chat)
            val seq = messages.single().seq
            val destination = PhoneRoute.App(app, AppRoute(app, chat.id, seq.toLong()))
            val phone = PhoneInstallation(owner, program.title, plugins, time.clock) { Services }
            val links = phone.tools.links
            val first = phone.pages(time.scope)
            val next = phone.pages(time.scope)
            var original by mutableStateOf(true)
            var replacement by mutableStateOf(false)
            try {
                withShell({
                    if (original) first.bindMessageLinks()
                    if (replacement) next.bindMessageLinks()
                }) { view ->
                    assertTrue(links.openEvidence(chat.id, seq))
                    replacement = true
                    view.settleShell()
                    original = false
                    view.settleShell()
                    assertTrue(links.openEvidence(chat.id, seq))
                    next.checkReturnPath(phone, destination, seq)
                }
                next.checkDisposal(phone, seq)
            } finally {
                next.mount.host.close()
                first.mount.host.close()
            }
        }
    }

    private fun InstalledSurfaces.checkReturnPath(
        phone: PhoneInstallation,
        destination: PhoneRoute.App<AppRoute>,
        seq: Int,
    ) {
        val inbox = PhoneRoute.App(app, AppRoute(app))
        val controller = mount.controller
        assertEquals(destination, controller.state.current)
        controller.back()
        assertEquals(inbox, controller.state.current)
        phone.tools.links.openFromChat(chat.id, seq)
        assertEquals(destination, controller.state.current)
        controller.back()
        assertEquals(inbox, controller.state.current)
        controller.back()
        assertEquals(PhoneRoute.Home, controller.state.current)
    }

    private fun InstalledSurfaces.checkDisposal(
        phone: PhoneInstallation,
        seq: Int,
    ) {
        // A closed navigator or a repeated route must not hide a leaked link.
        val home = AppRoute(app)
        mount.host.nav.open(app, home)
        assertTrue(mount.host.attachedTo(phone.owner))
        assertFalse(phone.tools.links.openEvidence(chat.id, seq))
        assertEquals(PhoneRoute.App(app, home), mount.controller.state.current)
    }

    private fun PhoneInstallation.pages(scope: CoroutineScope): InstalledSurfaces {
        val controller = ShellController(PhoneUiState<AppRoute>(locked = false), {}, {}, {})
        val routes = PluginRoutes<AppRoute, SurfaceRequest>(this.routes::destination, { _, route -> route.thread }, {})
        val pages = InstalledSurfaces(this, scope)
        pages.attach(controller.mount(owner, title, routes, services()) {})
        pages.mount.host.nav
            .open(app, AppRoute(app))
        return pages
    }

    private class Inbox : AppPlugin {
        var access: (() -> Boolean)? = null
        override val kind = "chat"
        override val defaultIcon get() = Icons.Phone
        override val labelKey = "inbox"

        override fun badge(state: SessionState): Int = state.director.notices.size

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            val current = rememberPageAccess()
            SideEffect { access = current }
        }
    }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }
}
