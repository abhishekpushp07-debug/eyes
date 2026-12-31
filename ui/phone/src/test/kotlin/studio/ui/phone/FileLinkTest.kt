package studio.ui.phone

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.script.model.ir.Body
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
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
import studio.ui.phone.shell.InstalledMount
import studio.ui.phone.shell.MessageLinks
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PluginRoutes
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.mount
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FileLinkTest {
    private val season = SeasonId("s1")
    private val page = AssetId("page")
    private val later = AssetId("later")
    private val pin = PinId("card")
    private val board = AppId("evidence")
    private val program = NoticeProgram(listOf(Op.Enter(chat), Op.Say(sender, Body.Text("A note"))), follow = false)
    private val title =
        program.title.copy(
            files =
                FileDirectory(
                    listOf(FileFolder("box", "Box")),
                    listOf(file(page, FileVisibility.Always), file(later, FileVisibility.Granted(PinId("no"), season))),
                ),
        )

    private fun file(
        id: AssetId,
        visible: FileVisibility,
    ) = FileDef(id, FileDetails("box", "Page", StoryDate(YEAR, ONE, ONE)), FileContent.Image(id), visible)

    @Test
    fun backFromTheFileLeadsToTheCardThatAsked() =
        phone { _, mount, links ->
            mount.host.nav.open(board, AppRoute(board))
            links.openFile(page, pin)
            val files = AppId("files")
            assertEquals(opened(files, Target.File(page)), mount.controller.state.current)
            mount.controller.back()
            assertEquals(opened(board, Target.Pin(pin)), mount.controller.state.current)
            mount.controller.back()
            assertEquals(PhoneRoute.Home, mount.controller.state.current)
            links.openFile(page)
            assertEquals(PhoneRoute.Home, mount.controller.state.current, "no page has asked")
        }

    @Test
    fun aPageThatAsksWithoutACardIsFoundAsItWasWithTheListBelow() =
        phone { _, mount, links ->
            val thread = AppRoute(app, chat.id)
            mount.host.nav.open(app, AppRoute(app))
            mount.host.nav.push(thread)
            links.openFile(page)
            mount.controller.back()
            assertEquals(PhoneRoute.App(app, thread), mount.controller.state.current)
            mount.controller.back()
            assertEquals(opened(app, null), mount.controller.state.current)
        }

    @Test
    fun nothingOpensThatIsNotOnThisPhoneNow() =
        phone { time, mount, links ->
            val controller = mount.controller
            mount.host.nav.open(board, AppRoute(board))
            val before = controller.state

            fun closed(why: String) {
                links.openFile(page, pin)
                assertEquals(before.stack, controller.state.stack, why)
            }
            links.openFile(later, pin)
            links.openFile(AssetId("unknown"), pin)
            assertSame(before, controller.state, "a file nobody has shown him")
            val busy = Overlay("busy", required = false, coversContext = false)
            controller.dispatch(PhoneAction.ShowOverlay(busy))
            closed("something else lies over the page")
            controller.dispatch(PhoneAction.HideOverlay(busy.key))
            controller.dispatch(PhoneAction.Lock)
            closed("the phone is locked")
            controller.dispatch(PhoneAction.Unlock)
            val session = time.director
            val played = session.state.value.playback
            session.intent(Intent.Route("title", null, played))
            session.intent(Intent.RestartEpisode)
            time.unlock()
            assertNotEquals(played, session.state.value.playback)
            assertNotNull(session.revealedFiles(session.state.value))
            closed("the evening began again")
        }

    @Test
    fun aPhoneThatIsPutAwayOpensNothing() =
        phone { _, mount, links ->
            mount.host.nav.open(board, AppRoute(board))
            links.detach(mount)
            links.openFile(page, pin)
            assertEquals(opened(board, null), mount.controller.state.current)
        }

    private fun opened(
        id: AppId,
        target: Target?,
    ) = PhoneRoute.App(id, AppRoute(id, target = target))

    private fun VirtualDirector<TitleSession, *>.unlock() {
        director.intent(Intent.SetPace(Pace.INSTANT))
        director.intent(Intent.Unlock())
        advanceUntilIdle()
    }

    private fun phone(check: (VirtualDirector<TitleSession, *>, InstalledMount, MessageLinks) -> Unit) =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, program.episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            time.unlock()
            val plugins = Plugins(listOf("chat", "files", "evidence").map(::Page), listOf(Card))
            val phone = PhoneInstallation(time.director, title, plugins, time.clock) { Services }
            val controller = ShellController(PhoneUiState<AppRoute>(locked = false), {}, {}, {})
            val routes =
                PluginRoutes<AppRoute, SurfaceRequest>(phone.routes::destination, { _, route -> route.thread }, {})
            val mount = controller.mount(time.director, title, routes, phone.services()) {}
            mount.host.use {
                phone.tools.links.attach(phone, mount)
                check(time, mount, phone.tools.links)
            }
        }

    private class Page(
        override val kind: String,
    ) : AppPlugin {
        override val defaultIcon get() = Icons.File
        override val labelKey get() = kind

        override fun badge(state: SessionState): Int = 0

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
        const val YEAR = 2028
        const val ONE = 1
    }
}
