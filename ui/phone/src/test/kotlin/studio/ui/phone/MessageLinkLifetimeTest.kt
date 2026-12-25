package studio.ui.phone

import androidx.compose.runtime.Composable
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
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.Target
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
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PluginRoutes
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.mount
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MessageLinkLifetimeTest {
    private val program = NoticeProgram(listOf(Op.Enter(chat), Op.Say(sender, Body.Text("A note"))), follow = false)
    private val plugins = Plugins(listOf(Inbox), listOf(Card))

    @Test
    fun retiringTheOldMountKeepsTheReplacementUntilItsOwnDisposal() {
        program.session().use { time ->
            time.advance(START)
            val owner = time.director
            owner.intent(Intent.SetPace(Pace.INSTANT))
            val notices = owner.state.value.director.notices
            owner.intent(Intent.Unlock(notices.single()))
            time.advanceUntilIdle()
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
        val routes = PluginRoutes<AppRoute, SurfaceRequest>({ null }, { _, route -> route.thread }, {})
        val pages = InstalledSurfaces(this, scope)
        pages.attach(controller.mount(owner, title, routes, services()) {})
        pages.mount.host.nav
            .open(app, AppRoute(app))
        return pages
    }

    private object Inbox : AppPlugin {
        override val kind = "chat"
        override val defaultIcon get() = Icons.Phone
        override val labelKey = "inbox"

        override fun badge(state: SessionState): Int = state.director.notices.size

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) = Unit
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

    private companion object {
        const val START = 0L
    }
}
