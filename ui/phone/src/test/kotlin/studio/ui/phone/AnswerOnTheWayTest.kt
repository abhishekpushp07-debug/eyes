package studio.ui.phone

import androidx.compose.runtime.Composable
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.icons.Icons
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.player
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
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.PluginRoutes
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.mount
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The story waits until the player opens a chat. It does not matter which way leads him there. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AnswerOnTheWayTest {
    /** The pencil, a banner, the shade and the lock all end here. */
    @Test
    fun theNoticeAnswersBeforeThePageOpens() = check(answers = true) { mount.navigation.open(chat) }

    /** A search result and the source of a piece of evidence. */
    @Test
    fun aLineThatIsShownInItsChatAnswersToo() =
        check(answers = true) { installation.tools.links.openFromChat(chat.id, it) }

    @Test
    fun aLinkInsideAnAppAnswersToo() {
        check(answers = true) { mount.host.nav.push(AppRoute(app, chat.id)) }
        check(answers = true) { mount.host.nav.open(app, AppRoute(app, chat.id)) }
    }

    /** Evidence that travels to a proof, the list, another chat, and a group, which answers on its own page. */
    @Test
    fun whatDoesNotLeadIntoTheChatAnswersNothing() {
        check(answers = false) { assertTrue(installation.tools.links.openEvidence(chat.id, it)) }
        check(answers = false) { mount.host.nav.open(app, AppRoute(app)) }
        check(answers = false) { mount.navigation.open(group) }
        check(answers = false, wanted = group.id) { mount.navigation.open(group) }
    }

    private fun check(
        answers: Boolean,
        wanted: ThreadId = chat.id,
        way: InstalledSurfaces.(Int) -> Unit,
    ) {
        val (program, episode) = waitingFor(wanted)
        program.session(episode).use { time ->
            val owner = time.director
            owner.intent(Intent.SetPace(Pace.INSTANT))
            time.advanceUntilIdle()
            val notices = owner.state.value.director.notices
            owner.intent(Intent.Unlock(notices.last()))
            time.advanceUntilIdle()
            val before = owner.state.value
            assertEquals(Presentation.ACTION, before.interaction?.present)
            val pages = time.pages(program.title)
            pages.mount.controller.dispatch(PhoneAction.OpenApp(app, AppRoute(app)))
            withShell({ pages.bindMessageLinks() }) { view ->
                val lines = before.view.items(chat)
                pages.way(lines.first().seq)
                time.advanceUntilIdle()
                view.settleShell()
                assertEquals(answers, owner.state.value.interaction == null)
            }
            pages.mount.host.close()
        }
    }

    private fun waitingFor(thread: ThreadId): Pair<NoticeProgram, EpisodePack> {
        val note = Op.Say(sender, Body.Text("A note"))
        val open = OptionDef("Open", targets = listOf(Target.Thread(thread)))
        val question = InteractionDef(Presentation.ACTION, null, Resolution.OPTIONAL, "Open it", null, listOf(open))
        val later = Op.Say(player, Body.Text("Later"))
        val ops = listOf(Op.Enter(group), note, Op.Enter(chat), note, Op.Ask(FIRST), later)
        val program = NoticeProgram(ops, follow = false)
        return program to EpisodePack(program.episode.header, program.episode.ops, listOf(question))
    }

    private fun VirtualDirector<TitleSession, SessionState>.pages(title: TitlePack): InstalledSurfaces {
        val plugins = Plugins(listOf(Inbox), listOf(Card))
        val phone = PhoneInstallation(director, title, plugins, clock) { Services }
        val controller = ShellController(PhoneUiState<AppRoute>(locked = false), {}, {}, {})
        val find: (Ctx) -> PhoneRoute.App<AppRoute>? = { phone.routes.destination(it) }
        val routes = PluginRoutes<AppRoute, SurfaceRequest>(find, { _, route -> route.thread }, {})
        return InstalledSurfaces(phone, scope).also {
            it.attach(controller.mount(director, title, routes, phone.services()) {})
        }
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
        const val FIRST = 0
    }
}
